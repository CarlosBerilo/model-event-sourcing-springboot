package com.cbs.model.bs.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AlertaFraudeGeradoEvent(
        UUID eventoId,
        String alertaId,
        String usuarioId,
        List<String> transacoesId,
        int quantidadeTransacoes,
        BigDecimal valorTotalAcumulado,
        String ultimoCartaoToken,
        List<String> motivos,
        Instant janelaInicio,
        Instant janelaFim,
        Instant dataHoraGeracao,
        int schemaVersion
) {
    public AlertaFraudeGeradoEvent {
        transacoesId = List.copyOf(transacoesId);
        motivos = List.copyOf(motivos);
    }
}
