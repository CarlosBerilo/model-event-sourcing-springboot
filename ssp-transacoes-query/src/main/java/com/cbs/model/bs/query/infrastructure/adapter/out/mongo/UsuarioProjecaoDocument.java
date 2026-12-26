package com.cbs.model.bs.query.infrastructure.adapter.out.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document("usuarios_projecao")
public class UsuarioProjecaoDocument {
    @Id
    private String usuarioId;

    private List<String> cartoesMascara = new ArrayList<>();
    private String statusBloqueio = "ATIVO";
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal volumeTotal = BigDecimal.ZERO;
    private long quantidadeTransacoes;
    private Instant ultimaTransacaoEm;
    private List<TransacaoResumoDocument> transacoes = new ArrayList<>();
    private List<AlertaResumoDocument> alertas = new ArrayList<>();
    private List<String> eventosProcessados = new ArrayList<>();
    private Instant ultimaAtualizacao;

    protected UsuarioProjecaoDocument() {
    }

    public UsuarioProjecaoDocument(String usuarioId) {
        this.usuarioId = usuarioId;
        this.ultimaAtualizacao = Instant.now();
    }

    public void iniciarComTransacao(String eventoId, TransacaoResumoDocument transacao) {
        eventosProcessados.add(eventoId);
        cartoesMascara.add(transacao.cartaoMascarado());
        volumeTotal = transacao.valor();
        quantidadeTransacoes = 1;
        ultimaTransacaoEm = transacao.dataHora();
        transacoes.add(transacao);
        ultimaAtualizacao = Instant.now();
    }

    public void iniciarComAlerta(String eventoId, AlertaResumoDocument alerta) {
        eventosProcessados.add(eventoId);
        alertas.add(alerta);
        statusBloqueio = "BLOQUEADO";
        ultimaAtualizacao = Instant.now();
    }

    public void registrarEvento(String eventoId, String cartaoMascarado, TransacaoResumoDocument transacao) {
        eventosProcessados.add(eventoId);
        if (!cartoesMascara.contains(cartaoMascarado)) {
            cartoesMascara.add(cartaoMascarado);
        }
        volumeTotal = volumeTotal.add(transacao.valor());
        quantidadeTransacoes++;
        if (ultimaTransacaoEm == null || transacao.dataHora().isAfter(ultimaTransacaoEm)) {
            ultimaTransacaoEm = transacao.dataHora();
        }
        transacoes.add(transacao);
        if (transacoes.size() > 100) {
            transacoes.removeFirst();
        }
        ultimaAtualizacao = Instant.now();
    }

    public void registrarAlerta(String eventoId, AlertaResumoDocument alerta) {
        eventosProcessados.add(eventoId);
        alertas.add(alerta);
        statusBloqueio = "BLOQUEADO";
        if (alertas.size() > 100) {
            alertas.removeFirst();
        }
        ultimaAtualizacao = Instant.now();
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public List<String> getCartoesMascara() {
        return cartoesMascara;
    }

    public String getStatusBloqueio() {
        return statusBloqueio;
    }

    public BigDecimal getVolumeTotal() {
        return volumeTotal;
    }

    public long getQuantidadeTransacoes() {
        return quantidadeTransacoes;
    }

    public Instant getUltimaTransacaoEm() {
        return ultimaTransacaoEm;
    }

    public List<TransacaoResumoDocument> getTransacoes() {
        return transacoes;
    }

    public List<AlertaResumoDocument> getAlertas() {
        return alertas;
    }

    public Instant getUltimaAtualizacao() {
        return ultimaAtualizacao;
    }
}
