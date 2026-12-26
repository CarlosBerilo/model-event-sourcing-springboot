package com.cbs.model.bs.query.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AlertaResponse(
        String alertaId,
        String usuarioId,
        List<String> transacoesId,
        int quantidadeTransacoes,
        BigDecimal valorTotalAcumulado,
        List<String> motivos,
        Instant janelaInicio,
        Instant janelaFim,
        Instant dataHoraGeracao
) {
    public AlertaResponse {
        transacoesId = List.copyOf(transacoesId);
        motivos = List.copyOf(motivos);
    }
}
