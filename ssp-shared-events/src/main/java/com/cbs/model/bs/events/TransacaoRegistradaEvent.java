package com.cbs.model.bs.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransacaoRegistradaEvent(
        UUID eventoId,
        String transacaoId,
        String usuarioId,
        String cartaoToken,
        String cartaoUltimosQuatroDigitos,
        String bandeira,
        BigDecimal valor,
        String moeda,
        int parcelas,
        StatusTransacao status,
        Estabelecimento estabelecimento,
        CanalTransacao canal,
        String dispositivoIp,
        Instant dataHoraNegocio,
        Instant dataHoraIngestao,
        String correlationId,
        String causalId,
        int schemaVersion
) {
    public static TransacaoRegistradaEvent criar(Transacao transacao, String correlationId) {
        return new TransacaoRegistradaEvent(
                UUID.randomUUID(), transacao.id(), transacao.usuarioId(), transacao.cartao().token(),
                transacao.cartao().ultimosQuatroDigitos(), transacao.cartao().bandeira(),
                transacao.valor(), transacao.moeda(), transacao.parcelas(), transacao.status(),
                transacao.estabelecimento(), transacao.canal(), transacao.dispositivoIp(),
                transacao.dataHora(), Instant.now(), correlationId, null, 1
        );
    }
}
