package com.cbs.model.bs.command.application.port;

import com.cbs.model.bs.command.application.RegistrarTransacaoResponse;
import com.cbs.model.bs.events.StatusTransacao;

public interface AlterarStatusTransacaoUseCase {
    RegistrarTransacaoResponse executar(String transacaoId, StatusTransacao status, String motivo, String correlationId);
}
