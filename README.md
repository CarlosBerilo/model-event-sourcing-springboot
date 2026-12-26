# SentinelStream — Plataforma Antifraude em Tempo Real

O SentinelStream surgiu como projeto de demonstração de soluções e padrões usados em arquiteturas orientadas a eventos e mensageria. 

- **Arquitetura de Sistemas:** 
   -  **Arquitetura Hexagonal (Ports & Adapters)** 
   -  **EDA** (Event-Driven Architecture) 
   -  **CQRS** (Command Query Responsibility Segregation) 
   -  **API Gateway** 
- **Consistência e Dados:** 
   -  **Transactional Outbox Pattern** com polling via `FOR UPDATE SKIP LOCKED` (prevenção de *Dual Write*) 
   -  **Idempotência**  
   -  **Persistência Poliglota** (PostgreSQL, MongoDB, Redis e RocksDB) 
   -  **Consistência Eventual** 
- **Stream Processing:**
   -  Processamento *stateful* com **Kafka Streams** 
   -  **Sliding Windows** (janela deslizante de 1 minuto com *grace period* de 5s)
   - **Anti-Flood** 
- **Resiliência e Segurança:**
   -  **Dead Letter Topics (DLT)** com *Exponential Backoff*
   -  **Bloqueio preventivo** (*Fail-Fast*) no Redis com TTL de 15 minutos
   -  **Máquina de Estados** para ciclo de vida da transação
- **Observabilidade e Cloud-Native:**
   -  **Actuator/Prometheus**
   -  **Grafana**
   -  **Kafdrop**

Obs: Para detalhes aprofundados da topologia e regras de negócio, consulte [ARCHITECTURE.md](./ARCHITECTURE.md).

## Arquitetura

| Componente | Porta | Responsabilidade |
|---|---:|---|
| `sentinel-stream-web` | 5173 | Interface web pura para registro de transações, extrato e alertas |
| `ssp-api-gateway` | 8080 | Ponto único de entrada, rotas, CORS, rate limit Redis e Swagger agregado |
| `ssp-transacoes-command` | 8081 | Comandos de escrita, PostgreSQL, idempotência e outbox |
| `ssp-fraude-processor` | 8082 | Motor Kafka Streams e detecção antifraude em janela de 1 minuto |
| `ssp-transacoes-query` | 8083 | Projeções de leitura no MongoDB, consultas e cache Redis |
| `ssp-notificacao-bloqueio` | 8084 | Bloqueio preventivo no Redis e tratamento de falhas (DLT) |
| `ssp-shared-events` | — | Contratos de eventos imutáveis (Java Records) e Enums versionados |
| `ssp-observability` | — | Configurações de scraping do Prometheus e datasources do Grafana |
| PostgreSQL / MongoDB / Redis | 5432 / 27017 / 6379 | Persistência transacional, projeção de leitura e cache/bloqueio |
| Kafka / Kafdrop | 9092 / 9000 | Streaming de eventos (KRaft) e inspeção visual dos tópicos |
| Prometheus / Grafana | 9090 / 3000 | Coleta de métricas e dashboards provisionados |

O fluxo HTTP grava a transação, a chave de idempotência e o evento de outbox na mesma transação ACID do PostgreSQL. Um relay assíncrono publica os eventos no Kafka após o commit. O processor calcula os gatilhos antifraude em memória/RocksDB e publica alertas, enquanto os serviços de consulta e bloqueio consomem os eventos em grupos independentes.

## Conceitos e Padrões Aplicados

- **Arquitetura de Sistemas:** Microsserviços em Monorepo Maven, **Arquitetura Hexagonal (Ports & Adapters)**, **EDA** (Event-Driven Architecture), **CQRS** (Command Query Responsibility Segregation) e **API Gateway**.
- **Consistência e Dados:** **Transactional Outbox Pattern** com polling via `FOR UPDATE SKIP LOCKED` (prevenção de *Dual Write*), **Idempotência** na entrada via `Idempotency-Key`, **Persistência Poliglota** (PostgreSQL, MongoDB, Redis e RocksDB) e **Consistência Eventual**.
- **Stream Processing:** Processamento *stateful* com **Kafka Streams**, **Sliding Windows** (janela deslizante de 1 minuto com *grace period* de 5s), supressão de alertas (*Anti-Flood*) e regras em tempo real (*Velocity Check*, limite financeiro e *Impossible Travel*).
- **Resiliência e Segurança:** **Dead Letter Topics (DLT)** com *Exponential Backoff*, bloqueio preventivo (*Fail-Fast*) no Redis com TTL de 15 minutos, **Máquina de Estados** para ciclo de vida da transação, invalidação explícita de cache e mascaramento de dados sensíveis (sem tráfego ou log de PAN).
- **Observabilidade e Cloud-Native:** Métricas via Actuator/Prometheus, dashboards no Grafana, inspeção de tópicos no Kafdrop e arquitetura preparada para escalabilidade horizontal (HPA) e *StatefulSets* no Kubernetes.

## Executar localmente

Requisitos: Java 21, Maven 3.9+, Node 22+ (para desenvolvimento do frontend) e Docker Compose.

```bash
cp .env.example .env
docker compose up --build
```

O primeiro início baixa imagens e dependências e pode levar alguns minutos. Endpoints locais:

- **Frontend Web:** <http://localhost:5173>
- **Swagger Agregado:** <http://localhost:8080/swagger-ui.html>
- **Kafdrop:** <http://localhost:9000>
- **Prometheus:** <http://localhost:9090>
- **Grafana:** <http://localhost:3000> (credenciais: `admin` / `local-admin`)

> Os valores de `.env.example` são apenas para desenvolvimento local; substitua-os antes de qualquer ambiente compartilhado.

Para encerrar sem apagar os dados persistidos:

```bash
docker compose down
```

Para remover os dados e volumes locais:

```bash
docker compose down -v
```

## Construir e testar

Backend e módulos Maven:

```bash
mvn test
mvn package
```

Frontend:

```bash
cd sentinel-stream-web
npm install
npm run build
npm run dev
```

O Vite encaminha `/api`, `/command` e `/query` ao gateway em `localhost:8080`.

## APIs

- `POST /api/v1/transacoes` — exige `Idempotency-Key`; grava transação e publica `TransacaoRegistradaEvent`.
- `PUT /api/v1/transacoes/{id}/status` — valida a máquina de estados e publica `TransacaoStatusAlteradoEvent`.
- `GET /api/v1/consultas/usuarios/{usuarioId}` — extrato consolidado, alertas e status de bloqueio.
- `GET /api/v1/consultas/alertas?page=0&size=20` — alertas paginados.
- `GET /api/v1/consultas/alertas/{alertaId}` — detalhe do alerta.

Exemplo de criação (`POST /api/v1/transacoes`):

```json
{
  "id": "tx-demo-001",
  "codigoAutorizacao": "auth-001",
  "usuarioId": "cliente-demo-01",
  "cartao": {
    "token": "tok-demo-8c31",
    "ultimosQuatroDigitos": "1842",
    "bandeira": "VISA",
    "tipo": "CREDITO"
  },
  "valor": 125.5,
  "moeda": "BRL",
  "parcelas": 1,
  "status": "APROVADA",
  "estabelecimento": {
    "nome": "Mercado Central",
    "categoriaMcc": "5411",
    "cidade": "São Paulo",
    "estado": "SP",
    "pais": "BR"
  },
  "canal": "ECOMMERCE",
  "dispositivoIp": "painel-web",
  "dataHora": "2026-11-29T14:00:00Z"
}
```

Use um novo UUID no header `Idempotency-Key` por operação e reutilize-o somente em retentativas da mesma solicitação. O PAN do cartão não faz parte do contrato nem deve ser enviado.

## Tópicos Kafka

- **Principais:** `transacoes`, `transacoes-atualizadas` e `alertas-fraude`.
- **Dead Letter Topics (DLT):** `transacoes-dlt`, `transacoes-query-dlt` e `alertas-fraude-dlt`.

O perfil Compose usa um broker único em modo KRaft e fator de replicação 1 para desenvolvimento, não representando a configuração de alta disponibilidade indicada para produção.

## Notas de operação e ambientes

- **Segurança e Autenticação:** A plataforma local roda sem autenticação federada. Antes de expor APIs fora da rede de desenvolvimento, integre um provedor OIDC/JWT e aplique autorização por usuário.
- **Privacidade de Dados:** Os detalhes de cartão guardados nas projeções são mascarados; PAN e payloads HTTP completos não são registrados em log.
- **Consistência e Bloqueio:** A consulta de usuário reflete o bloqueio Redis por 15 minutos. Como os eventos são projetados assincronamente, extrato e alertas podem levar alguns instantes para atualizar.
- **Ambiente Local vs. Produção:** O `docker-compose.yml` foi otimizado para subir todo o ecossistema localmente com baixo consumo de memória (1 broker Kafka em modo KRaft, 1 réplica por serviço). Para produção/alta escala (3.000+ usuários simultâneos), a arquitetura está preparada para Kubernetes com HPA nos serviços *stateless*, *StatefulSet* com disco SSD para preservar o estado do RocksDB no Kafka Streams e tópicos configurados com `min.insync.replicas=2`.
