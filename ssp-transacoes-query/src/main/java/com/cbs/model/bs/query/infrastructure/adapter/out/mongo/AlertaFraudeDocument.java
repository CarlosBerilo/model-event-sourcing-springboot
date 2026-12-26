package com.cbs.model.bs.query.infrastructure.adapter.out.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Document("alertas_fraude")
public record AlertaFraudeDocument(
        @Id String alertaId,
        @Indexed(unique = true) String eventoId,
        String usuarioId,
        List<String> transacoesId,
        int quantidadeTransacoes,
        BigDecimal valorTotalAcumulado,
        List<String> motivos,
        Instant janelaInicio,
        Instant janelaFim,
        Instant dataHoraGeracao
) {
    public AlertaFraudeDocument {
        transacoesId = List.copyOf(transacoesId);
        motivos = List.copyOf(motivos);
    }
}
