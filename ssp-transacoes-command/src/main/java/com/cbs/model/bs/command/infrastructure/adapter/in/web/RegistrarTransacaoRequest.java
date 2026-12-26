package com.cbs.model.bs.command.infrastructure.adapter.in.web;

import com.cbs.model.bs.events.CanalTransacao;
import com.cbs.model.bs.events.DadosCartao;
import com.cbs.model.bs.events.Estabelecimento;
import com.cbs.model.bs.events.StatusTransacao;
import com.cbs.model.bs.events.Transacao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.Instant;

public record RegistrarTransacaoRequest(
        @NotBlank String id,
        String codigoAutorizacao,
        @NotBlank String usuarioId,
        @NotNull @Valid DadosCartao cartao,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal valor,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String moeda,
        @Min(1) @Max(24) int parcelas,
        @NotNull StatusTransacao status,
        @NotNull @Valid Estabelecimento estabelecimento,
        @NotNull CanalTransacao canal,
        String dispositivoIp,
        @NotNull Instant dataHora
) {
    public Transacao paraDominio() {
        return new Transacao(id, codigoAutorizacao, usuarioId, cartao, valor, moeda,
                parcelas, status, estabelecimento, canal, dispositivoIp, dataHora);
    }
}
