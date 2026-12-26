package com.cbs.model.bs.events;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum StatusTransacao {
    PRE_AUTORIZADA,
    APROVADA,
    NEGADA,
    CAPTURADA,
    ESTORNADA,
    CHARGEBACK;

    private static final Map<StatusTransacao, Set<StatusTransacao>> TRANSICOES = Map.of(
            PRE_AUTORIZADA, EnumSet.of(APROVADA, NEGADA, ESTORNADA),
            APROVADA, EnumSet.of(CAPTURADA, ESTORNADA, CHARGEBACK),
            NEGADA, EnumSet.noneOf(StatusTransacao.class),
            CAPTURADA, EnumSet.of(ESTORNADA, CHARGEBACK),
            ESTORNADA, EnumSet.noneOf(StatusTransacao.class),
            CHARGEBACK, EnumSet.noneOf(StatusTransacao.class)
    );

    public boolean permite(StatusTransacao proximo) {
        return TRANSICOES.get(this).contains(proximo);
    }
}
