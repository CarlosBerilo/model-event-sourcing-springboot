package com.cbs.model.bs.query.infrastructure.adapter.in.web;

import com.cbs.model.bs.query.application.ProjecaoNaoEncontradaException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class QueryApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(QueryApiExceptionHandler.class);

    @ExceptionHandler(ProjecaoNaoEncontradaException.class)
    public ResponseEntity<QueryApiError> handleNotFound(
            ProjecaoNaoEncontradaException exception, HttpServletRequest request
    ) {
        return error(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", exception.getMessage(), request);
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<QueryApiError> handleBadRequest(Exception exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", exception.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<QueryApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Falha inesperada na API de consulta; path={}", request.getRequestURI(), exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Ocorreu uma falha inesperada", request);
    }

    private ResponseEntity<QueryApiError> error(
            HttpStatus status, String code, String message, HttpServletRequest request
    ) {
        return ResponseEntity.status(status).body(new QueryApiError(
                code, message, Instant.now(), request.getRequestURI(), List.of()
        ));
    }
}
