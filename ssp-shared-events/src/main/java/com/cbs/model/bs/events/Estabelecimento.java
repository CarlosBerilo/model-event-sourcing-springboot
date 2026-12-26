package com.cbs.model.bs.events;

import java.util.Objects;

public record Estabelecimento(String nome, String categoriaMcc, String cidade, String estado, String pais) {
    public Estabelecimento {
        Objects.requireNonNull(nome, "Nome do estabelecimento é obrigatório");
        Objects.requireNonNull(categoriaMcc, "MCC é obrigatório");
        Objects.requireNonNull(cidade, "Cidade é obrigatória");
        Objects.requireNonNull(estado, "Estado é obrigatório");
        Objects.requireNonNull(pais, "País é obrigatório");
        if (!categoriaMcc.matches("\\d{4}")) {
            throw new IllegalArgumentException("MCC deve conter quatro dígitos");
        }
    }
}
