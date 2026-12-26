# SentinelStream — Real-Time Anti-Fraud Platform

Event-driven (**EDA**) and **CQRS** platform for real-time card fraud detection and blocking, built with **Java 21** (`com.cbs.model.bs`), **Spring Boot 3.4.13**, **Apache Kafka / Kafka Streams**, **React (TypeScript)**, and modules organized using ports and adapters.

---

## 1. Architectural Decisions & Best Practices

* **Java 21:** Shared event contracts use immutable `records`; the configured Spring Boot version is 3.4.13.
* **Ports and adapters separation:** Services separate use cases and inbound/outbound adapters; Spring configurations handle dependency composition.
* **Inbound idempotency:** `POST /api/v1/transacoes` requires an `Idempotency-Key`; the result and the transaction are persisted in PostgreSQL.
* **Sliding Windows & Anti-Flood in Kafka Streams:** `SlidingWindows` aggregates events in a 1-minute window with a 5-second grace period. Persistent local state limits repeated alert emission per user.
* **Resilience & Observability:** Invalid transaction events are routed to `transacoes-dlt`; query and blocking consumers use exponential retries and dedicated DLTs. Actuator exposes health and Prometheus endpoints; Kafdrop, Prometheus, and Grafana are available in Compose.
* **React frontend as presentation layer:** The interface dispatches commands and queries projections; business and anti-fraud rules remain in the Java services.

---

## 2. Overview

The main flow writes transactions and outbox events to PostgreSQL, publishes events to Kafka after commit, and processes anti-fraud rules in Kafka Streams. Alerts are consumed in parallel by the query service and the service that applies temporary blocks in Redis. There is no integration with an external push notification provider.

---

## 3. Topology

```mermaid
flowchart LR
    R["React Web :5173"]
    G["API Gateway :8080"]
    C["ssp-transacoes-command :8081"]
    PG[("PostgreSQL")]
    OUT["Outbox Relay"]
    K1["transacoes"]
    K2["transacoes-atualizadas"]
    F["ssp-fraude-processor :8082"]
    RS[("RocksDB")]
    K3["alertas-fraude"]
    Q["ssp-transacoes-query :8083"]
    MG[("MongoDB")]
    RD[("Redis")]
    N["ssp-notificacao-bloqueio :8084"]
    DLT1["transacoes-dlt"]
    DLT2["transacoes-query-dlt"]
    DLT3["alertas-fraude-dlt"]
    BROKER["Kafka KRaft :9092"]
    KAF["Kafdrop :9000"]
    PROM["Prometheus :9090"]
    GRAF["Grafana :3000"]

    R -->|POST or PUT| G
    R -->|GET| G
    G --> C
    G --> Q
    C --> PG
    C --> RD
    PG --> OUT
    OUT --> K1
    OUT --> K2
    K1 --> F
    F --> RS
    F -->|anti-fraud alert| K3
    F -. invalid event .-> DLT1
    K1 --> Q
    K2 --> Q
    K3 --> Q
    Q --> MG
    Q --> RD
    Q -. consumption failure .-> DLT2
    K3 --> N
    N --> RD
    N -. consumption failure .-> DLT3
    KAF -. inspects .-> BROKER
    BROKER --- K1
    BROKER --- K2
    BROKER --- K3
    BROKER --- DLT1
    BROKER --- DLT2
    BROKER --- DLT3
    PROM -. scrapes metrics .-> G
    PROM -. scrapes metrics .-> C
    PROM -. scrapes metrics .-> F
    PROM -. scrapes metrics .-> Q
    PROM -. scrapes metrics .-> N
    GRAF --> PROM
```

---

## 4. Repository Structure (Monorepo)

```text
sentinel-stream-platform/
├── pom.xml                         # Parent POM (Java 21, Spring Boot 3.4.13)
├── docker-compose.yml              # Kafka (KRaft), Kafdrop, Postgres, Mongo, Redis, Prometheus, Grafana
├── ssp-observability/                  # Prometheus scraping and Grafana datasource configurations
├── ssp-shared-events/                  # Immutable contracts (Java Records) and shared Enums
├── ssp-api-gateway/                    # Port 8080: Spring Cloud Gateway + CORS + OpenAPI Aggregator
├── ssp-transacoes-command/          # Port 8081: ACID Writes, Idempotency, and Transactional Outbox
├── ssp-fraude-processor/            # Port 8082: Kafka Streams (1-min SlidingWindows)
├── ssp-transacoes-query/            # Port 8083: CQRS Read Model (MongoDB + Redis Cache)
├── ssp-notificacao-bloqueio/        # Port 8084: Redis Blocking + DLT
└── sentinel-stream-web/                   # Port 5173: React + TypeScript Application (Pure View)
```

---

## 5. Dual Write in `ssp-transacoes-command` (Transactional Outbox Pattern)

* **Problem avoided:** Writing to PostgreSQL and calling `KafkaTemplate.send()` directly in the same flow creates a *Dual Write* risk — if the database commits and the Kafka broker fluctuates or fails milliseconds later, the event is lost and the anti-fraud engine never receives the transaction.
* **Implementation guarantee:**
  * The `outbox_events` table is written within the **same PostgreSQL `@Transactional` transaction** alongside the `transacoes` table so no events are lost if the broker fluctuates.
  * An asynchronous *Relay/Poller* (`@Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")`) reads up to 50 `PENDING` records using `SELECT ... FOR UPDATE SKIP LOCKED`, sends them to Kafka with `acks=all` using `usuarioId` as the partition key, and marks the event as published upon broker acknowledgment. Failures apply backoff and a retry limit.

---

## 6. Project Details

### 1. `ssp-api-gateway` (Port 8080 — Single Entry Point)
* **Responsibility:** Hides internal topology (8081, 8083), centralizes CORS for `sentinel-stream-web` (`:5173`), applies Rate Limiting with Redis, and unifies Swagger UI across all services.
* **Routing:**
  * `POST` or `PUT` on `/api/v1/transacoes/**` ➔ `ssp-transacoes-command` (PostgreSQL).
  * `GET` on `/api/v1/consultas/**` ➔ `ssp-transacoes-query` (MongoDB).

### 2. `ssp-transacoes-command` (Port 8081 — PostgreSQL Write & Update)
* **Responsibility:** Receives new purchases (`POST /api/v1/transacoes`) and lifecycle updates (`PUT /api/v1/transacoes/{id}/status` — `CAPTURADA`, `ESTORNADA`, `CHARGEBACK`).
* **Database:** PostgreSQL with Flyway (`transacoes` + `outbox_events`).
* **Redis Integration:** Checks the user's preventive block and returns `HTTP 422` when active. Idempotency is persisted in PostgreSQL.

### 3. `ssp-fraude-processor` (Port 8082 — Kafka Streams Streaming Engine)
* **Responsibility:** Pure in-memory/RocksDB processing with no REST controllers or database drivers (PostgreSQL/MongoDB) to avoid I/O bottlenecks.
* **Stream Rules:**
  1. **Ignore Recurring Transactions:** Filters `canal != CanalTransacao.RECORRENTE` before windowing to avoid false positives on monthly subscriptions.
  2. **Monitor Brute Force:** Counts both `APROVADA` and `NEGADA` purchases.
  3. **Triggers (1-minute Sliding Window):**
     * Four or more transactions within 1 minute (any channel, including `CONTACTLESS_NFC`); **OR**
     * Cumulative amount > R$ 2,000.00 within 1 minute on the `ECOMMERCE` channel; **OR**
     * In-person purchases (`POS_CHIP`) in different cities within the same window (*Impossible Travel*).

### 4. `ssp-transacoes-query` (Port 8083 — MongoDB + Redis Read & Reporting)
* **Responsibility:** Exposes fast query APIs (`GET /api/v1/consultas/usuarios/{id}`, `GET /api/v1/consultas/alertas`).
* **Persistence & Cache:** Consumes `transacoes`, `transacoes-atualizadas`, and `alertas-fraude`, updates projections in MongoDB, and explicitly invalidates the user's cache in Redis on every event.

### 5. `ssp-notificacao-bloqueio` (Port 8084 — Blocking & Recovery)
* **Responsibility:** Consumes alerts without blocking the streaming engine and applies preventive blocks in Redis.
* **Flow:** Consumes `alertas-fraude`, uses a processing key to prevent duplicates, writes `fraude:bloqueio:{usuarioId}` with a 15-minute TTL, invalidates the user's query cache, and routes permanent failures to `alertas-fraude-dlt`. The service does not send push notifications or rely on third-party credentials.

### 6. `sentinel-stream-web` (Port 5173 — React + TypeScript as View Layer)
* **Responsibility:** Lean web interface acting strictly as a presentation layer (with no embedded domain logic or simulations).
* **Features:**
  * Input form mapping transaction fields to `POST /api/v1/transacoes` (sending `Idempotency-Key`).
  * Query and reporting dashboard rendering consolidated data from `GET /api/v1/consultas/usuarios/{id}` (block status, total volume, emitted alerts, and transaction status updates).

---

## 7. Port Map & Local Observability

| Service / Tool | Port | Local URL |
| :--- | :--- | :--- |
| **SentinelStream Web (`sentinel-stream-web`)** | `5173` | `http://localhost:5173` |
| **API Gateway + Swagger (`ssp-api-gateway`)** | `8080` | `http://localhost:8080/swagger-ui.html` |
| **Command Service (`ssp-transacoes-command`)** | `8081` | `http://localhost:8081/actuator/health` |
| **Fraud Processor (`ssp-fraude-processor`)** | `8082` | `http://localhost:8082/actuator/prometheus` |
| **Query Service (`ssp-transacoes-query`)** | `8083` | `http://localhost:8083/actuator/health` |
| **Notification & Blocking (`ssp-notificacao-bloqueio`)** | `8084` | `http://localhost:8084/actuator/health` |
| **Kafdrop (Kafka Topics UI)** | `9000` | `http://localhost:9000` |
| **Prometheus (Metrics Scraping)** | `9090` | `http://localhost:9090` |
| **Grafana (Dashboards & Alerts)** | `3000` | `http://localhost:3000` |
