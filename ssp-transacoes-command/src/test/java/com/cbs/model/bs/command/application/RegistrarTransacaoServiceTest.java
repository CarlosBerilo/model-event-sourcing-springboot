package com.cbs.model.bs.command.application;

import com.cbs.model.bs.command.application.exception.ConflitoIdempotenciaException;
import com.cbs.model.bs.command.application.exception.UsuarioBloqueadoException;
import com.cbs.model.bs.command.application.port.BloqueioUsuarioPort;
import com.cbs.model.bs.command.application.port.IdempotenciaPort;
import com.cbs.model.bs.command.application.port.OutboxRepositoryPort;
import com.cbs.model.bs.command.application.port.TransacaoRepositoryPort;
import com.cbs.model.bs.events.CanalTransacao;
import com.cbs.model.bs.events.DadosCartao;
import com.cbs.model.bs.events.Estabelecimento;
import com.cbs.model.bs.events.StatusTransacao;
import com.cbs.model.bs.events.TipoCartao;
import com.cbs.model.bs.events.Transacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistrarTransacaoServiceTest {
    private TransacaoRepositoryPort transacaoRepository;
    private IdempotenciaPort idempotencia;
    private BloqueioUsuarioPort bloqueioUsuario;
    private OutboxRepositoryPort outboxRepository;
    private RegistrarTransacaoService service;

    @BeforeEach
    void setUp() {
        transacaoRepository = mock(TransacaoRepositoryPort.class);
        idempotencia = mock(IdempotenciaPort.class);
        bloqueioUsuario = mock(BloqueioUsuarioPort.class);
        outboxRepository = mock(OutboxRepositoryPort.class);
        service = new RegistrarTransacaoService(
                transacaoRepository, idempotencia, bloqueioUsuario, outboxRepository
        );
    }

    @Test
    void shouldReturnOriginalResponseWhenIdempotencyKeyIsRetried() {
        Transacao transacao = transacao();
        RegistrarTransacaoResponse original = new RegistrarTransacaoResponse(
                transacao.id(), transacao.status(), Instant.parse("2026-01-01T00:00:00Z")
        );
        when(idempotencia.buscarResposta(transacao.usuarioId(), "key-1", transacao))
                .thenReturn(Optional.of(original));

        RegistrarTransacaoResponse result = service.executar(transacao, "key-1", "correlation-1");

        assertThat(result).isEqualTo(original);
        verify(transacaoRepository, never()).salvar(transacao);
        verify(outboxRepository, never()).salvar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldSaveTransactionAndOutboxForNewRequest() {
        Transacao transacao = transacao();
        when(idempotencia.buscarResposta(transacao.usuarioId(), "key-1", transacao)).thenReturn(Optional.empty());
        when(bloqueioUsuario.estaBloqueado(transacao.usuarioId())).thenReturn(false);
        when(transacaoRepository.buscarPorId(transacao.id())).thenReturn(Optional.empty());

        RegistrarTransacaoResponse result = service.executar(transacao, "key-1", "correlation-1");

        assertThat(result.transacaoId()).isEqualTo(transacao.id());
        assertThat(result.status()).isEqualTo(StatusTransacao.APROVADA);
        verify(transacaoRepository).salvar(transacao);
        verify(idempotencia).salvar(transacao.usuarioId(), "key-1", transacao, result);
        verify(outboxRepository).salvar(org.mockito.ArgumentMatchers.any(OutboxMessage.class));
    }

    @Test
    void shouldRejectNewRequestWhenUserIsBlocked() {
        Transacao transacao = transacao();
        when(idempotencia.buscarResposta(transacao.usuarioId(), "key-1", transacao)).thenReturn(Optional.empty());
        when(bloqueioUsuario.estaBloqueado(transacao.usuarioId())).thenReturn(true);

        assertThatThrownBy(() -> service.executar(transacao, "key-1", "correlation-1"))
                .isInstanceOf(UsuarioBloqueadoException.class);
        verify(transacaoRepository, never()).salvar(transacao);
    }

    @Test
    void shouldRejectTransactionIdAlreadyUsedByAnotherRequest() {
        Transacao transacao = transacao();
        when(idempotencia.buscarResposta(transacao.usuarioId(), "key-1", transacao)).thenReturn(Optional.empty());
        when(bloqueioUsuario.estaBloqueado(transacao.usuarioId())).thenReturn(false);
        when(transacaoRepository.buscarPorId(transacao.id())).thenReturn(Optional.of(transacao));

        assertThatThrownBy(() -> service.executar(transacao, "key-1", "correlation-1"))
                .isInstanceOf(ConflitoIdempotenciaException.class);
        verify(outboxRepository, never()).salvar(org.mockito.ArgumentMatchers.any());
    }

    private Transacao transacao() {
        return new Transacao(
                "tx-1", "auth-1", "user-1",
                new DadosCartao("tok-1", "1234", "VISA", TipoCartao.CREDITO),
                new BigDecimal("125.50"), "BRL", 1, StatusTransacao.APROVADA,
                new Estabelecimento("Loja", "5411", "São Paulo", "SP", "BR"),
                CanalTransacao.ECOMMERCE, null, Instant.parse("2026-01-01T00:00:00Z")
        );
    }
}
