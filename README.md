# SentinelStream — Plataforma Antifraude em Tempo Real

Monorepo Maven com contratos Kafka versionados, microsserviços Spring Boot, React e infraestrutura local em Docker Compose. O escopo segue [projeto-kafka-stream-base-v1.md](./projeto-kafka-stream-base-v1.md).

## Arquitetura

| Componente | Porta | Responsabilidade |
|---|---:|---|
| `sentinel-stream-web` | 5173 | Registro de transações, extrato e alertas |
| `ssp-api-gateway` | 8080 | Rotas, CORS, rate limit Redis e Swagger agregado |
| `ssp-transacoes-command` | 8081 | Comandos, PostgreSQL, idempotência e outbox |
| `ssp-fraude-processor` | 8082 | Kafka Streams e detecção em janela de 1 minuto |
| `ssp-transacoes-query` | 8083 | Projeções MongoDB, consultas e cache Redis |
| `ssp-notificacao-bloqueio` | 8084 | Bloqueio Redis, push OneSignal e DLT |
| PostgreSQL / MongoDB / Redis | 5432 / 27017 / 6379 | Persistência transacional, projeção e cache |
| Kafka / Kafdrop | 9092 / 9000 | Eventos e inspeção dos tópicos |
| Prometheus / Grafana | 9090 / 3000 | Métricas e dashboard provisionado |

O fluxo HTTP grava transação, chave de idempotência e evento outbox na mesma transação PostgreSQL. O relay publica no Kafka depois do commit. O processor calcula os gatilhos antifraude e publica alertas; query e notification consomem os eventos em grupos independentes.

## Executar localmente

Requisitos: Java 21, Maven 3.9+, Node 22+ (para desenvolvimento do frontend) e Docker Compose.

```bash
cp .env.example .env
docker compose up --build
```

O primeiro início baixa imagens e dependências e pode levar alguns minutos. A interface fica em <http://localhost:5173>, o Swagger agregado em <http://localhost:8080/swagger-ui.html>, Kafdrop em <http://localhost:9000>, Prometheus em <http://localhost:9090> e Grafana em <http://localhost:3000>. Credenciais do Grafana local: `admin` / `local-admin`.

Os valores de `.env.example` são apenas para desenvolvimento local; substitua-os antes de qualquer ambiente compartilhado. As credenciais do OneSignal são opcionais no modo local. Sem elas, o serviço continua aplicando o bloqueio Redis e registra o push como `SKIPPED`.

Para encerrar sem apagar os dados persistidos:

```bash
docker compose down
```

Para remover os dados locais, execute `docker compose down -v` conscientemente.

## Construir e testar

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

- `POST /api/v1/transacoes` — exige `Idempotency-Key`; grava transação e `TransacaoRegistradaEvent`.
- `PUT /api/v1/transacoes/{id}/status` — valida a máquina de estados e grava `TransacaoStatusAlteradoEvent`.
- `GET /api/v1/consultas/usuarios/{usuarioId}` — extrato consolidado.
- `GET /api/v1/consultas/alertas?page=0&size=20` — alertas paginados.
- `GET /api/v1/consultas/alertas/{alertaId}` — detalhe do alerta.

Exemplo de criação:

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

Use um novo UUID no header `Idempotency-Key` por operação e reutilize-o somente em retentativas da mesma solicitação. PAN não faz parte do contrato nem deve ser enviado.

## Tópicos Kafka

`transacoes`, `transacoes-atualizadas`, `alertas-fraude`, `alertas-fraude-dlt` e `transacoes-dlt`. O perfil Compose usa uma réplica por tópico para desenvolvimento; não representa a configuração de alta disponibilidade indicada para produção.

## Notas de operação

- A plataforma local usa configuração de desenvolvimento, sem autenticação/autorização federada. Antes de expor APIs fora da máquina/rede de desenvolvimento, integrar um provedor OIDC/JWT e aplicar autorização por usuário.
- Os detalhes de cartão guardados nas projeções são mascarados; PAN e payloads HTTP completos não são registrados em log.
- A consulta de usuário reflete o bloqueio Redis por 15 minutos; como os eventos são projetados assincronamente, extrato e alertas podem levar alguns instantes para atualizar.
- A configuração Compose usa um broker Kafka, logo não valida replicação, `min.insync.replicas=2` ou alta disponibilidade. Dimensione a topologia e ajuste os tópicos em produção.
- O estado de idempotência é persistido no PostgreSQL e o bloqueio/estado de notificação usa Redis. A retenção atual das chaves PostgreSQL é operacional e deve ser definida conforme política de auditoria.



## Separação Clara de Ambientes (Local vs. Produção):
	• "O docker-compose.yml foi otimizado para subir todo o ecossistema localmente com baixo consumo de memória (1 broker Kafka em modo KRaft, 1 réplica por serviço)."
	• "Para produção/alta escala (3.000+ usuários simultâneos), a arquitetura já está preparada para Kubernetes com HPA nos serviços stateless e StatefulSet com disco SSD para preservar o estado do RocksDB no Kafka Streams."