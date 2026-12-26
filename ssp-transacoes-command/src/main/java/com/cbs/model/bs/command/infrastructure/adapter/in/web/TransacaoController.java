package com.cbs.model.bs.command.infrastructure.adapter.in.web;

import com.cbs.model.bs.command.application.RegistrarTransacaoResponse;
import com.cbs.model.bs.command.application.port.AlterarStatusTransacaoUseCase;
import com.cbs.model.bs.command.application.port.RegistrarTransacaoUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transacoes")
public class TransacaoController {
    private final RegistrarTransacaoUseCase registrarTransacao;
    private final AlterarStatusTransacaoUseCase alterarStatus;

    public TransacaoController(
            RegistrarTransacaoUseCase registrarTransacao,
            AlterarStatusTransacaoUseCase alterarStatus
    ) {
        this.registrarTransacao = registrarTransacao;
        this.alterarStatus = alterarStatus;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<RegistrarTransacaoResponse> registrar(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(name = "X-Correlation-ID", required = false) String correlationId,
            @Valid @RequestBody RegistrarTransacaoRequest request
    ) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key é obrigatório");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(
                registrarTransacao.executar(request.paraDominio(), idempotencyKey, correlationIdOrNew(correlationId))
        );
    }

    @PutMapping("/{id}/status")
    @Transactional
    public ResponseEntity<RegistrarTransacaoResponse> alterarStatus(
            @PathVariable String id,
            @RequestHeader(name = "X-Correlation-ID", required = false) String correlationId,
            @Valid @RequestBody AlterarStatusRequest request
    ) {
        return ResponseEntity.ok(alterarStatus.executar(
                id, request.status(), request.motivo(), correlationIdOrNew(correlationId)
        ));
    }

    private String correlationIdOrNew(String correlationId) {
        return correlationId == null || correlationId.isBlank() ? UUID.randomUUID().toString() : correlationId;
    }
}
