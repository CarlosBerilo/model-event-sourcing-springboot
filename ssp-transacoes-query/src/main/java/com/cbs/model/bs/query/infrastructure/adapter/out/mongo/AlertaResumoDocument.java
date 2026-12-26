package com.cbs.model.bs.query.infrastructure.adapter.out.mongo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AlertaResumoDocument(
        String alertaId,
        int quantidadeTransacoes,
        BigDecimal valorTotalAcumulado,
        List<String> motivos,
        Instant dataHoraGeracao
) {
    public AlertaResumoDocument {
        motivos = List.copyOf(motivos);
    }
}
