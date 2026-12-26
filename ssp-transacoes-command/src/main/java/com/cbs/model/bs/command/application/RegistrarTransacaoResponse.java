package com.cbs.model.bs.command.application;

import com.cbs.model.bs.events.StatusTransacao;

import java.time.Instant;

public record RegistrarTransacaoResponse(String transacaoId, StatusTransacao status, Instant criadaEm) {
}
