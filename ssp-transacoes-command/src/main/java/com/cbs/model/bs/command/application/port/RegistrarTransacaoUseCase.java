package com.cbs.model.bs.command.application.port;

import com.cbs.model.bs.command.application.RegistrarTransacaoResponse;
import com.cbs.model.bs.events.Transacao;

public interface RegistrarTransacaoUseCase {
    RegistrarTransacaoResponse executar(Transacao transacao, String idempotencyKey, String correlationId);
}
