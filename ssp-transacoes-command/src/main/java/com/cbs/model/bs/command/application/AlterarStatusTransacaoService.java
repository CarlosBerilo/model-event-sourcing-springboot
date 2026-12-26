package com.cbs.model.bs.command.application;

import com.cbs.model.bs.command.application.exception.TransacaoNaoEncontradaException;
import com.cbs.model.bs.command.application.exception.TransicaoInvalidaException;
import com.cbs.model.bs.command.application.port.AlterarStatusTransacaoUseCase;
import com.cbs.model.bs.command.application.port.OutboxRepositoryPort;
import com.cbs.model.bs.command.application.port.TransacaoRepositoryPort;
import com.cbs.model.bs.events.StatusTransacao;
import com.cbs.model.bs.events.Transacao;
import com.cbs.model.bs.events.TransacaoStatusAlteradoEvent;

import java.time.Instant;
import java.util.UUID;

public class AlterarStatusTransacaoService implements AlterarStatusTransacaoUseCase {
    private final TransacaoRepositoryPort transacaoRepository;
    private final OutboxRepositoryPort outboxRepository;

    public AlterarStatusTransacaoService(
            TransacaoRepositoryPort transacaoRepository,
            OutboxRepositoryPort outboxRepository
    ) {
        this.transacaoRepository = transacaoRepository;
        this.outboxRepository = outboxRepository;
    }

    @Override
    public RegistrarTransacaoResponse executar(
            String transacaoId,
            StatusTransacao status,
            String motivo,
            String correlationId
    ) {
        Transacao atual = transacaoRepository.buscarPorId(transacaoId)
                .orElseThrow(() -> new TransacaoNaoEncontradaException(transacaoId));
        if (!atual.status().permite(status)) {
            throw new TransicaoInvalidaException(atual.status(), status);
        }

        Transacao atualizada = new Transacao(
                atual.id(), atual.codigoAutorizacao(), atual.usuarioId(), atual.cartao(),
                atual.valor(), atual.moeda(), atual.parcelas(), status, atual.estabelecimento(),
                atual.canal(), atual.dispositivoIp(), atual.dataHora()
        );
        Instant alteradaEm = Instant.now();
        TransacaoStatusAlteradoEvent evento = new TransacaoStatusAlteradoEvent(
                UUID.randomUUID(), atual.id(), atual.usuarioId(), atual.status(), status, motivo,
                alteradaEm, correlationId, null, 1
        );

        transacaoRepository.salvar(atualizada);
        outboxRepository.salvar(new OutboxMessage(
                atual.id(), evento.getClass().getSimpleName(), "transacoes-atualizadas",
                atual.usuarioId(), evento, alteradaEm
        ));
        return new RegistrarTransacaoResponse(atual.id(), status, alteradaEm);
    }
}
