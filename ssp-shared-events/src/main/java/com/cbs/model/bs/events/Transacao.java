package com.cbs.model.bs.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record Transacao(
        String id,
        String codigoAutorizacao,
        String usuarioId,
        DadosCartao cartao,
        BigDecimal valor,
        String moeda,
        int parcelas,
        StatusTransacao status,
        Estabelecimento estabelecimento,
        CanalTransacao canal,
        String dispositivoIp,
        Instant dataHora
) {
    public Transacao {
        Objects.requireNonNull(id, "Identificador é obrigatório");
        Objects.requireNonNull(usuarioId, "Usuário é obrigatório");
        Objects.requireNonNull(cartao, "Cartão é obrigatório");
        Objects.requireNonNull(valor, "Valor é obrigatório");
        Objects.requireNonNull(moeda, "Moeda é obrigatória");
        Objects.requireNonNull(status, "Status é obrigatório");
        Objects.requireNonNull(estabelecimento, "Estabelecimento é obrigatório");
        Objects.requireNonNull(canal, "Canal é obrigatório");
        Objects.requireNonNull(dataHora, "Data da transação é obrigatória");
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("Valor deve ser positivo");
        }
        if (parcelas < 1 || parcelas > 24) {
            throw new IllegalArgumentException("Parcelas deve estar entre 1 e 24");
        }
        if (!moeda.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Moeda deve ser um código ISO de três letras");
        }
    }
}
