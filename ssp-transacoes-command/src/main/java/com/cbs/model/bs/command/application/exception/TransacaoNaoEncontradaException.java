package com.cbs.model.bs.command.application.exception;

public class TransacaoNaoEncontradaException extends RuntimeException {
    public TransacaoNaoEncontradaException(String transacaoId) {
        super("Transação não encontrada: " + transacaoId);
    }
}
