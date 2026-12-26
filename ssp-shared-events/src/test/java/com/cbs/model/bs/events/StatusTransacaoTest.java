package com.cbs.model.bs.events;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StatusTransacaoTest {
    @Test
    void shouldAllowOnlyLifecycleTransitionsFromSpecification() {
        assertThat(StatusTransacao.PRE_AUTORIZADA.permite(StatusTransacao.APROVADA)).isTrue();
        assertThat(StatusTransacao.APROVADA.permite(StatusTransacao.CHARGEBACK)).isTrue();
        assertThat(StatusTransacao.NEGADA.permite(StatusTransacao.APROVADA)).isFalse();
        assertThat(StatusTransacao.ESTORNADA.permite(StatusTransacao.CAPTURADA)).isFalse();
    }
}
