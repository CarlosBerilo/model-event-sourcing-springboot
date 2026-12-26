package com.cbs.model.bs.command.infrastructure.adapter.in.web;

import com.cbs.model.bs.events.StatusTransacao;
import jakarta.validation.constraints.NotNull;

public record AlterarStatusRequest(@NotNull StatusTransacao status, String motivo) {
}
