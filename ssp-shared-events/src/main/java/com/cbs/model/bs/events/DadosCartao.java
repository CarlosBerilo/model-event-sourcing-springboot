package com.cbs.model.bs.events;

import java.util.Objects;

public record DadosCartao(String token, String ultimosQuatroDigitos, String bandeira, TipoCartao tipo) {
    public DadosCartao {
        Objects.requireNonNull(token, "Token do cartão é obrigatório");
        Objects.requireNonNull(ultimosQuatroDigitos, "Últimos quatro dígitos são obrigatórios");
        Objects.requireNonNull(bandeira, "Bandeira é obrigatória");
        Objects.requireNonNull(tipo, "Tipo do cartão é obrigatório");
        if (!ultimosQuatroDigitos.matches("\\d{4}")) {
            throw new IllegalArgumentException("Os últimos quatro dígitos devem conter exatamente quatro números");
        }
    }
}
