package com.cbs.model.bs.command.application.exception;

import com.cbs.model.bs.events.StatusTransacao;

public class TransicaoInvalidaException extends RuntimeException {
    public TransicaoInvalidaException(StatusTransacao atual, StatusTransacao solicitado) {
        super("Transição de status não permitida: " + atual + " para " + solicitado);
    }
}
