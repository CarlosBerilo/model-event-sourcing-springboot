# SentinelStream — Plataforma Antifraude em Tempo Real

Plataforma orientada a eventos (**EDA**) e **CQRS** para detecção e bloqueio de fraudes em cartões em tempo real, construída em **Java 21** (`com.cbs.model.bs`), **Spring Boot 3.4.13**, **Apache Kafka / Kafka Streams**, **React (TypeScript)** e módulos organizados com ports e adaptadores.

---

## 1. Decisões Arquiteturais e Boas Práticas

* **Java 21:** Contratos de eventos compartilhados usam `records` imutáveis; a versão configurada do Spring Boot é 3.4.13.
* **Separação por ports e adaptadores:** Os serviços separam casos de uso e adaptadores de entrada/saída; configurações Spring fazem a composição de dependências.
* **Idempotência na entrada:** O `POST /api/v1/transacoes` exige `Idempotency-Key`; o resultado e a transação são persistidos no PostgreSQL.
* **Sliding Windows & Anti-Flood no Kafka Streams:** `SlidingWindows` agrega eventos em janela de 1 minuto com 5 segundos de grace. O estado local persistente limita a emissão repetida de alertas por usuário.
* **Resiliência & Observabilidade:** Eventos inválidos de transação vão para `transacoes-dlt`; os consumers de consulta e bloqueio usam retentativas exponenciais e DLTs próprias. Actuator expõe health e Prometheus; Kafdrop, Prometheus e Grafana estão disponíveis no Compose.
* **Frontend React como camada de apresentação:** A interface envia comandos e consulta as projeções; as regras de negócio e antifraude permanecem nos serviços Java.

---

## 2. Visão Geral

O fluxo principal grava transações e eventos de outbox no PostgreSQL, publica eventos no Kafka após o commit e processa regras antifraude no Kafka Streams. Os alertas são consumidos em paralelo pelo serviço de consulta e pelo serviço que aplica bloqueios temporários no Redis. Não há integração com provedor externo de push.

---

## 3. Topologia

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

    R -->|POST ou PUT| G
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
    F -->|alerta antifraude| K3
    F -. evento inválido .-> DLT1
    K1 --> Q
    K2 --> Q
    K3 --> Q
    Q --> MG
    Q --> RD
    Q -. falha de consumo .-> DLT2
    K3 --> N
    N --> RD
    N -. falha de consumo .-> DLT3
    KAF -. inspeciona .-> BROKER
    BROKER --- K1
    BROKER --- K2
    BROKER --- K3
    BROKER --- DLT1
    BROKER --- DLT2
    BROKER --- DLT3
    PROM -. coleta métricas .-> G
    PROM -. coleta métricas .-> C
    PROM -. coleta métricas .-> F
    PROM -. coleta métricas .-> Q
    PROM -. coleta métricas .-> N
    GRAF --> PROM
```

---

## 4. Estrutura do Repositório (Monorepo)

```text
sentinel-stream-platform/
├── pom.xml                         # POM pai (Java 21, Spring Boot 3.4.13)
├── docker-compose.yml              # Kafka (KRaft), Kafdrop, Postgres, Mongo, Redis, Prometheus, Grafana
├── ssp-observability/                  # Configurações de scraping Prometheus e datasource Grafana
├── ssp-shared-events/                  # Contratos imutáveis (Java Records) e Enums compartilhados
├── ssp-api-gateway/                    # Porta 8080: Spring Cloud Gateway + CORS + OpenAPI Aggregator
├── ssp-transacoes-command/          # Porta 8081: Escrita ACID, Idempotência e Transactional Outbox
├── ssp-fraude-processor/            # Porta 8082: Kafka Streams (SlidingWindows 1 min)
├── ssp-transacoes-query/            # Porta 8083: CQRS Read Model (MongoDB + Cache Redis)
├── ssp-notificacao-bloqueio/        # Porta 8084: Bloqueio Redis + DLT
└── sentinel-stream-web/                   # Porta 5173: Aplicação React + TypeScript (View Pura)
```

---

## 5. Dual Write no `ssp-transacoes-command` (Transactional Outbox Pattern)

* **Problema evitado:** Gravar no PostgreSQL e chamar `KafkaTemplate.send()` diretamente no mesmo fluxo gera risco de *Dual Write* — se o banco commitar e o broker Kafka oscilar ou falhar milissegundos depois, o evento se perde e o motor antifraude nunca recebe a transação.
* **Garantia na implementação:**
  * A tabela `outbox_events` é gravada na **mesma transação `@Transactional` do PostgreSQL** junto com a tabela `transacoes` para não perder eventos se o broker oscilar.
  * Um *Relay/Poller* assíncrono (`@Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")`) lê até 50 registros `PENDING` com `SELECT ... FOR UPDATE SKIP LOCKED`, envia ao Kafka com `acks=all` usando `usuarioId` como chave de partição e marca o evento como publicado após a confirmação do broker. Falhas têm backoff e limite de tentativas.

---

## 6. Detalhamento dos Projetos

### 1. `ssp-api-gateway` (Porta 8080 — Porta de Entrada Única)
* **Responsabilidade:** Esconder a topologia interna (8081, 8083), centralizar CORS para o `sentinel-stream-web` (`:5173`), aplicar Rate Limiting com Redis e unificar o Swagger UI de todos os serviços.
* **Roteamento:**
  * `POST` ou `PUT` em `/api/v1/transacoes/**` ➔ `ssp-transacoes-command` (PostgreSQL).
  * `GET` em `/api/v1/consultas/**` ➔ `ssp-transacoes-query` (MongoDB).

### 2. `ssp-transacoes-command` (Porta 8081 — Escrita & Atualização no PostgreSQL)
* **Responsabilidade:** Receber novas compras (`POST /api/v1/transacoes`) e atualizações de ciclo de vida (`PUT /api/v1/transacoes/{id}/status` — `CAPTURADA`, `ESTORNADA`, `CHARGEBACK`).
* **Banco de Dados:** PostgreSQL com Flyway (`transacoes` + `outbox_events`).
* **Integração com Redis:** Consulta o bloqueio preventivo do usuário e retorna `HTTP 422` quando ativo. A idempotência é persistida no PostgreSQL.

### 3. `ssp-fraude-processor` (Porta 8082 — Motor de Streaming Kafka Streams)
* **Responsabilidade:** Processamento puro em memória/RocksDB sem controllers REST nem drivers de banco de dados (PostgreSQL/MongoDB) para evitar gargalos de I/O.
* **Regras no Fluxo:**
  1. **Ignorar Recorrências:** Filtra `canal != CanalTransacao.RECORRENTE` antes da janela para evitar falsos positivos em assinaturas mensais.
  2. **Monitorar Força Bruta:** Considera compras `APROVADA` e `NEGADA` na contagem.
  3. **Gatilhos (Janela Deslizante de 1 minuto):**
     * Quatro ou mais transações em 1 minuto (qualquer canal, incluindo `CONTACTLESS_NFC`); **OU**
     * Soma acumulada > R$ 2.000,00 em 1 minuto no canal `ECOMMERCE`; **OU**
     * Compras presenciais (`POS_CHIP`) em cidades diferentes na mesma janela (*Impossible Travel*).

### 4. `ssp-transacoes-query` (Porta 8083 — Leitura & Relatórios no MongoDB + Redis)
* **Responsabilidade:** Expor APIs rápidas de consulta (`GET /api/v1/consultas/usuarios/{id}`, `GET /api/v1/consultas/alertas`).
* **Persistência & Cache:** Consome `transacoes`, `transacoes-atualizadas` e `alertas-fraude`, atualiza as projeções no MongoDB e invalida explicitamente o cache do usuário no Redis a cada evento.

### 5. `ssp-notificacao-bloqueio` (Porta 8084 — Bloqueio e recuperação)
* **Responsabilidade:** Consumir alertas sem bloquear o motor de streaming e aplicar o bloqueio preventivo no Redis.
* **Fluxo:** Consome `alertas-fraude`, usa chave de processamento para evitar duplicidade, grava `fraude:bloqueio:{usuarioId}` com TTL de 15 minutos, invalida o cache de consulta do usuário e encaminha falhas definitivas para `alertas-fraude-dlt`. O serviço não envia push nem depende de credenciais de terceiros.

### 6. `sentinel-stream-web` (Porta 5173 — React + TypeScript como Camada de View)
* **Responsabilidade:** Interface web enxuta atuando exclusivamente como camada de apresentação (sem lógica de domínio ou simulações embutidas).
* **Funcionalidades:**
  * Formulário de entrada mapeando os campos da transação para `POST /api/v1/transacoes` (enviando `Idempotency-Key`).
  * Painel de consultas e relatórios renderizando os dados consolidados de `GET /api/v1/consultas/usuarios/{id}` (status de bloqueio, volume total, alertas emitidos e atualização do status da transação).

---

## 7. Mapa de Portas & Observabilidade Local

| Serviço / Ferramenta | Porta | URL Local |
| :--- | :--- | :--- |
| **SentinelStream Web (`sentinel-stream-web`)** | `5173` | `http://localhost:5173` |
| **API Gateway + Swagger (`ssp-api-gateway`)** | `8080` | `http://localhost:8080/swagger-ui.html` |
| **Command Service (`ssp-transacoes-command`)** | `8081` | `http://localhost:8081/actuator/health` |
| **Fraude Processor (`ssp-fraude-processor`)** | `8082` | `http://localhost:8082/actuator/prometheus` |
| **Query Service (`ssp-transacoes-query`)** | `8083` | `http://localhost:8083/actuator/health` |
| **Notificação & Bloqueio (`ssp-notificacao-bloqueio`)** | `8084` | `http://localhost:8084/actuator/health` |
| **Kafdrop (UI de Tópicos Kafka)** | `9000` | `http://localhost:9000` |
| **Prometheus (Coleta de Métricas)** | `9090` | `http://localhost:9090` |
| **Grafana (Dashboards & Alertas)** | `3000` | `http://localhost:3000` |