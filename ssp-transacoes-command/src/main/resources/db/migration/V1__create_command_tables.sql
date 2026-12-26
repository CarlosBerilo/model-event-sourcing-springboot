CREATE TABLE transacoes (
    id VARCHAR(100) PRIMARY KEY,
    usuario_id VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL,
    transacao_json TEXT NOT NULL,
    criada_em TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_transacoes_usuario ON transacoes (usuario_id, criada_em DESC);

CREATE TABLE idempotency_records (
    id UUID PRIMARY KEY,
    usuario_id VARCHAR(100) NOT NULL,
    chave_hash VARCHAR(64) NOT NULL,
    payload_hash VARCHAR(64) NOT NULL,
    resposta_json TEXT NOT NULL,
    criada_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_idempotency_user_key UNIQUE (usuario_id, chave_hash)
);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(150) NOT NULL,
    topic VARCHAR(200) NOT NULL,
    partition_key VARCHAR(200) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    last_error TEXT
);

CREATE INDEX idx_outbox_pending ON outbox_events (next_attempt_at, created_at) WHERE status = 'PENDING';
