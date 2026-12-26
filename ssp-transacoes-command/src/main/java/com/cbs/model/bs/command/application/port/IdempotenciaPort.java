package com.cbs.model.bs.command.application.port;

import com.cbs.model.bs.command.application.RegistrarTransacaoResponse;
import com.cbs.model.bs.events.Transacao;

import java.util.Optional;

public interface IdempotenciaPort {
    Optional<RegistrarTransacaoResponse> buscarResposta(String usuarioId, String chave, Transacao transacao);

    void salvar(String usuarioId, String chave, Transacao transacao, RegistrarTransacaoResponse resposta);
}
