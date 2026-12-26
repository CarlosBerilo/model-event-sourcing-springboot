package com.cbs.model.bs.command.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "idempotency_records", uniqueConstraints = @UniqueConstraint(
        name = "uk_idempotency_user_key", columnNames = {"usuario_id", "chave_hash"}
))
public class IdempotenciaEntity {
    @Id
    private UUID id;

    @Column(name = "usuario_id", nullable = false)
    private String usuarioId;

    @Column(name = "chave_hash", length = 64,  nullable = false)
    private String chaveHash;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "resposta_json", nullable = false, columnDefinition = "text")
    private String respostaJson;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected IdempotenciaEntity() {
    }

    public IdempotenciaEntity(
            UUID id, String usuarioId, String chaveHash, String payloadHash, String respostaJson, Instant criadaEm
    ) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.chaveHash = chaveHash;
        this.payloadHash = payloadHash;
        this.respostaJson = respostaJson;
        this.criadaEm = criadaEm;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public String getRespostaJson() {
        return respostaJson;
    }
}
