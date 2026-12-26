package com.cbs.model.bs.command.infrastructure.adapter.in.web;

import com.cbs.model.bs.command.application.exception.ConflitoIdempotenciaException;
import com.cbs.model.bs.command.application.exception.TransacaoNaoEncontradaException;
import com.cbs.model.bs.command.application.exception.TransicaoInvalidaException;
import com.cbs.model.bs.command.application.exception.UsuarioBloqueadoException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request
    ) {
        List<String> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dados da requisição inválidos", request, errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableJson(
            HttpMessageNotReadableException exception, HttpServletRequest request
    ) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_JSON",
                "JSON inválido ou campos incompatíveis com o contrato", request, List.of());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleStatus(ResponseStatusException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED",
                exception.getReason(), request, List.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(
            IllegalArgumentException exception, HttpServletRequest request
    ) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(TransacaoNaoEncontradaException.class)
    public ResponseEntity<ApiError> handleNotFound(
            TransacaoNaoEncontradaException exception, HttpServletRequest request
    ) {
        return error(HttpStatus.NOT_FOUND, "TRANSACTION_NOT_FOUND", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler({ConflitoIdempotenciaException.class, TransicaoInvalidaException.class})
    public ResponseEntity<ApiError> handleConflict(RuntimeException exception, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "CONFLICT", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ObjectOptimisticLockingFailureException.class})
    public ResponseEntity<ApiError> handleConcurrentConflict(Exception exception, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "CONCURRENT_MODIFICATION",
                "A operação conflita com uma alteração concorrente", request, List.of());
    }

    @ExceptionHandler(UsuarioBloqueadoException.class)
    public ResponseEntity<ApiError> handleBlocked(UsuarioBloqueadoException exception, HttpServletRequest request) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "USER_BLOCKED", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Falha inesperada na API de comandos; path={}", request.getRequestURI(), exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Ocorreu uma falha inesperada", request, List.of());
    }

    private ResponseEntity<ApiError> error(
            HttpStatus status, String code, String message, HttpServletRequest request, List<String> errors
    ) {
        return ResponseEntity.status(status).body(
                new ApiError(code, message, Instant.now(), request.getRequestURI(), errors)
        );
    }
}
