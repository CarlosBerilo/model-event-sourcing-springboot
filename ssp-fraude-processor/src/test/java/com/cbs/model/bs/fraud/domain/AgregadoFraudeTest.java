package com.cbs.model.bs.fraud.domain;

import com.cbs.model.bs.events.CanalTransacao;
import com.cbs.model.bs.events.Estabelecimento;
import com.cbs.model.bs.events.StatusTransacao;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AgregadoFraudeTest {
    @Test
    void shouldTriggerOnFourthApprovedOrDeclinedTransaction() {
        AgregadoFraude agregado = AgregadoFraude.vazio();
        for (int index = 0; index < 3; index++) {
            agregado = agregado.adicionar(evento(index, CanalTransacao.POS_CHIP, "São Paulo", "10.00"));
        }

        assertThat(agregado.alertaEmitido()).isFalse();
        AgregadoFraude quarto = agregado.adicionar(evento(3, CanalTransacao.POS_CHIP, "São Paulo", "10.00"));
        AgregadoFraude quinto = quarto.adicionar(evento(4, CanalTransacao.POS_CHIP, "São Paulo", "10.00"));

        assertThat(quarto.motivos()).contains("QUATRO_OU_MAIS_TRANSACOES");
        assertThat(quinto.quantidadeTransacoes()).isEqualTo(5);
        assertThat(quinto.motivos()).containsExactly("QUATRO_OU_MAIS_TRANSACOES");
    }

    @Test
    void shouldTriggerWhenEcommerceVolumeExceedsTwoThousand() {
        AgregadoFraude agregado = AgregadoFraude.vazio()
                .adicionar(evento(1, CanalTransacao.ECOMMERCE, "São Paulo", "1000.00"))
                .adicionar(evento(2, CanalTransacao.ECOMMERCE, "São Paulo", "1000.01"));

        assertThat(agregado.motivos()).contains("VOLUME_ECOMMERCE_ACIMA_DE_2000");
    }

    @Test
    void shouldTriggerForPosPurchasesInDifferentCitiesAndContactlessFlood() {
        AgregadoFraude pos = AgregadoFraude.vazio()
                .adicionar(evento(1, CanalTransacao.POS_CHIP, "São Paulo", "10.00"))
                .adicionar(evento(2, CanalTransacao.POS_CHIP, "Rio de Janeiro", "10.00"));
        AgregadoFraude contactless = AgregadoFraude.vazio();
        for (int index = 0; index < 4; index++) {
            contactless = contactless.adicionar(
                    evento(index, CanalTransacao.CONTACTLESS_NFC, "São Paulo", "10.00")
            );
        }

        assertThat(pos.motivos()).contains("POS_CHIP_EM_CIDADES_DIFERENTES");
        assertThat(contactless.motivos()).contains("QUATRO_OU_MAIS_CONTACTLESS");
    }

    private TransacaoRegistradaEvent evento(int index, CanalTransacao canal, String cidade, String valor) {
        Instant instante = Instant.parse("2026-01-01T00:00:00Z").plusSeconds(index);
        return new TransacaoRegistradaEvent(
                UUID.randomUUID(), "tx-" + index, "usuario-1", "token-1", "1234", "VISA",
                new BigDecimal(valor), "BRL", 1,
                index % 2 == 0 ? StatusTransacao.APROVADA : StatusTransacao.NEGADA,
                new Estabelecimento("Loja", "5411", cidade, "SP", "BR"),
                canal, "192.0.2.1", instante, instante, "corr", null, 1
        );
    }
}
