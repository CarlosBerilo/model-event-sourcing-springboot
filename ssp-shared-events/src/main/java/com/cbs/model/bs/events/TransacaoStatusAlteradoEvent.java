package com.cbs.model.bs.events;

import java.time.Instant;
import java.util.UUID;

public record TransacaoStatusAlteradoEvent(
        UUID eventoId,
        String transacaoId,
        String usuarioId,
        StatusTransacao statusAnterior,
        StatusTransacao statusNovo,
        String motivo,
        Instant dataHora,
        String correlationId,
        String causalId,
        int schemaVersion
) {
}
