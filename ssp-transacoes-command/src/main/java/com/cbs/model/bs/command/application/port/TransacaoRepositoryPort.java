package com.cbs.model.bs.command.application.port;

import com.cbs.model.bs.events.Transacao;

import java.util.Optional;

public interface TransacaoRepositoryPort {
    Optional<Transacao> buscarPorId(String transacaoId);

    void salvar(Transacao transacao);
}
