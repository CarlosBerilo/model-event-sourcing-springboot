package com.cbs.model.bs.query.application;

import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.AlertaResumoDocument;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.TransacaoResumoDocument;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record UsuarioExtratoResponse(
        String usuarioId,
        List<String> cartoesMascara,
        String statusBloqueio,
        BigDecimal volumeTotal,
        long quantidadeTransacoes,
        Instant ultimaTransacaoEm,
        List<TransacaoResumoDocument> transacoes,
        List<AlertaResumoDocument> alertas,
        Instant ultimaAtualizacao
) {
    public UsuarioExtratoResponse {
        cartoesMascara = List.copyOf(cartoesMascara);
        transacoes = List.copyOf(transacoes);
        alertas = List.copyOf(alertas);
    }
}
