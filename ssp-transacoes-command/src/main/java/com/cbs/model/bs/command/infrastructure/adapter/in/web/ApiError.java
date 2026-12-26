package com.cbs.model.bs.command.infrastructure.adapter.in.web;

import java.time.Instant;
import java.util.List;

public record ApiError(String code, String message, Instant timestamp, String path, List<String> errors) {
    public ApiError {
        errors = List.copyOf(errors);
    }
}
