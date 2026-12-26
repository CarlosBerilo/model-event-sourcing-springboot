package com.cbs.model.bs.query.application;

public class ProjecaoNaoEncontradaException extends RuntimeException {
    public ProjecaoNaoEncontradaException(String recurso, String id) {
        super(recurso + " não encontrado: " + id);
    }
}
