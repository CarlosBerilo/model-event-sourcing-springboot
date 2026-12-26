package com.cbs.model.bs.command.application.exception;

public class ConflitoIdempotenciaException extends RuntimeException {
    public ConflitoIdempotenciaException() {
        super("A chave de idempotência já foi usada com outro conteúdo");
    }
}
