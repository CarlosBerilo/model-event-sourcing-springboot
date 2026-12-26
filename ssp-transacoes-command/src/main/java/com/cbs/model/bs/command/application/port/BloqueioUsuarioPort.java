package com.cbs.model.bs.command.application.port;

public interface BloqueioUsuarioPort {
    boolean estaBloqueado(String usuarioId);
}
