package com.cbs.model.bs.query.infrastructure.adapter.in.web;

import java.time.Instant;
import java.util.List;

public record QueryApiError(String code, String message, Instant timestamp, String path, List<String> errors) {
}
