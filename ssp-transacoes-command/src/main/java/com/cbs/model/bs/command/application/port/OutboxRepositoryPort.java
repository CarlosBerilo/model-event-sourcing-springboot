package com.cbs.model.bs.command.application.port;

import com.cbs.model.bs.command.application.OutboxMessage;

public interface OutboxRepositoryPort {
    void salvar(OutboxMessage mensagem);
}
