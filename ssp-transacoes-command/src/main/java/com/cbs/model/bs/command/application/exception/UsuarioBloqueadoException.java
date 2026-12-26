package com.cbs.model.bs.command.application.exception;

public class UsuarioBloqueadoException extends RuntimeException {
    public UsuarioBloqueadoException() {
        super("Operação não permitida para usuário bloqueado");
    }
}
