package com.cbs.model.bs.command.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "transacoes")
public class TransacaoEntity {
    @Id
    private String id;

    @Column(name = "usuario_id", nullable = false)
    private String usuarioId;

    @Column(nullable = false)
    private String status;

    @Column(name = "transacao_json", nullable = false, columnDefinition = "text")
    private String transacaoJson;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Version
    @Column(nullable = false)
    private Long version;

    protected TransacaoEntity() {
    }

    public TransacaoEntity(String id, String usuarioId, String status, String transacaoJson, Instant criadaEm) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.status = status;
        this.transacaoJson = transacaoJson;
        this.criadaEm = criadaEm;
    }

    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getStatus() {
        return status;
    }

    public String getTransacaoJson() {
        return transacaoJson;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public void atualizar(String usuarioId, String status, String transacaoJson) {
        this.usuarioId = usuarioId;
        this.status = status;
        this.transacaoJson = transacaoJson;
    }
}
