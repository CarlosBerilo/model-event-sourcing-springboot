package com.cbs.model.bs.command.application;

import com.cbs.model.bs.command.application.exception.ConflitoIdempotenciaException;
import com.cbs.model.bs.command.application.exception.UsuarioBloqueadoException;
import com.cbs.model.bs.command.application.port.BloqueioUsuarioPort;
import com.cbs.model.bs.command.application.port.IdempotenciaPort;
import com.cbs.model.bs.command.application.port.OutboxRepositoryPort;
import com.cbs.model.bs.command.application.port.RegistrarTransacaoUseCase;
import com.cbs.model.bs.command.application.port.TransacaoRepositoryPort;
import com.cbs.model.bs.events.Transacao;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;

import java.time.Instant;
import java.util.Objects;

public class RegistrarTransacaoService implements RegistrarTransacaoUseCase {
    private final TransacaoRepositoryPort transacaoRepository;
    private final IdempotenciaPort idempotencia;
    private final BloqueioUsuarioPort bloqueioUsuario;
    private final OutboxRepositoryPort outboxRepository;

    public RegistrarTransacaoService(
            TransacaoRepositoryPort transacaoRepository,
            IdempotenciaPort idempotencia,
            BloqueioUsuarioPort bloqueioUsuario,
            OutboxRepositoryPort outboxRepository
    ) {
        this.transacaoRepository = transacaoRepository;
        this.idempotencia = idempotencia;
        this.bloqueioUsuario = bloqueioUsuario;
        this.outboxRepository = outboxRepository;
    }

    @Override
    public RegistrarTransacaoResponse executar(Transacao transacao, String idempotencyKey, String correlationId) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key é obrigatório");
        }
        Objects.requireNonNull(transacao);

        var respostaAnterior = idempotencia.buscarResposta(transacao.usuarioId(), idempotencyKey, transacao);
        if (respostaAnterior.isPresent()) {
            return respostaAnterior.get();
        }
        if (bloqueioUsuario.estaBloqueado(transacao.usuarioId())) {
            throw new UsuarioBloqueadoException();
        }
        if (transacaoRepository.buscarPorId(transacao.id()).isPresent()) {
            throw new ConflitoIdempotenciaException();
        }

        Instant criadaEm = Instant.now();
        RegistrarTransacaoResponse resposta = new RegistrarTransacaoResponse(
                transacao.id(), transacao.status(), criadaEm
        );
        TransacaoRegistradaEvent evento = TransacaoRegistradaEvent.criar(transacao, correlationId);

        transacaoRepository.salvar(transacao);
        idempotencia.salvar(transacao.usuarioId(), idempotencyKey, transacao, resposta);
        outboxRepository.salvar(new OutboxMessage(
                transacao.id(), evento.getClass().getSimpleName(), "transacoes",
                transacao.usuarioId(), evento, criadaEm
        ));
        return resposta;
    }
}
