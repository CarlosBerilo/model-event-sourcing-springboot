package com.cbs.model.bs.query.infrastructure.adapter.out.mongo;

import com.cbs.model.bs.events.StatusTransacao;

import java.math.BigDecimal;
import java.time.Instant;

public record TransacaoResumoDocument(
        String transacaoId,
        BigDecimal valor,
        String moeda,
        StatusTransacao status,
        String canal,
        String estabelecimento,
        String cidade,
        String cartaoMascarado,
        Instant dataHora
) {
}
