package com.cbs.model.bs.fraud.infrastructure.config;

import com.cbs.model.bs.events.AlertaFraudeGeradoEvent;
import com.cbs.model.bs.events.CanalTransacao;
import com.cbs.model.bs.events.Estabelecimento;
import com.cbs.model.bs.events.StatusTransacao;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FraudeStreamsTopologyTest {
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void shouldEmitOnlyOneAlertFromFourthThroughSixthTransaction() throws Exception {
        try (TopologyTestDriver driver = createDriver()) {
            TestInputTopic<String, String> input = driver.createInputTopic(
                    "transacoes", new StringSerializer(), new StringSerializer()
            );
            TestOutputTopic<String, String> output = driver.createOutputTopic(
                    "alertas-fraude", new StringDeserializer(), new StringDeserializer()
            );
            Instant start = Instant.parse("2026-01-01T00:00:00Z");

            for (int index = 0; index < 3; index++) {
                enviar(input, evento(index, CanalTransacao.POS_CHIP), start);
            }
            assertThat(output.isEmpty()).isTrue();

            enviar(input, evento(3, CanalTransacao.POS_CHIP), start);
            assertThat(output.getQueueSize()).isEqualTo(1);
            AlertaFraudeGeradoEvent alerta = objectMapper.readValue(
                    output.readValue(), AlertaFraudeGeradoEvent.class
            );
            assertThat(alerta.quantidadeTransacoes()).isEqualTo(4);
            assertThat(alerta.motivos()).contains("QUATRO_OU_MAIS_TRANSACOES");

            enviar(input, evento(4, CanalTransacao.POS_CHIP), start);
            enviar(input, evento(5, CanalTransacao.POS_CHIP), start);

            assertThat(output.isEmpty()).isTrue();
        }
    }

    @Test
    void shouldIgnoreRecurringTransactionsAndSendInvalidPayloadToDlt() {
        try (TopologyTestDriver driver = createDriver()) {
            TestInputTopic<String, String> input = driver.createInputTopic(
                    "transacoes", new StringSerializer(), new StringSerializer()
            );
            TestOutputTopic<String, String> alerts = driver.createOutputTopic(
                    "alertas-fraude", new StringDeserializer(), new StringDeserializer()
            );
            TestOutputTopic<String, String> dlt = driver.createOutputTopic(
                    "transacoes-dlt", new StringDeserializer(), new StringDeserializer()
            );
            Instant start = Instant.parse("2026-01-01T00:00:00Z");
            for (int index = 0; index < 4; index++) {
                enviar(input, evento(index, CanalTransacao.RECORRENTE), start.plusSeconds(index));
            }
            input.pipeInput("usuario-1", "{invalid-json}", start.plusSeconds(5));

            assertThat(alerts.isEmpty()).isTrue();
            assertThat(dlt.readValue()).isEqualTo("{invalid-json}");
        }
    }

    @Test
    void shouldTriggerForEcommerceVolumeAboveTwoThousand() {
        try (TopologyTestDriver driver = createDriver()) {
            TestInputTopic<String, String> input = driver.createInputTopic(
                    "transacoes", new StringSerializer(), new StringSerializer()
            );
            TestOutputTopic<String, String> output = driver.createOutputTopic(
                    "alertas-fraude", new StringDeserializer(), new StringDeserializer()
            );
            Instant start = Instant.parse("2026-01-01T00:00:00Z");

            enviar(input, eventoComValor(1, CanalTransacao.ECOMMERCE, "São Paulo", "1000.00"), start);
            enviar(input, eventoComValor(2, CanalTransacao.ECOMMERCE, "São Paulo", "1000.01"), start.plusSeconds(1));

            assertThat(output.isEmpty()).isFalse();
            AlertaFraudeGeradoEvent alerta = objectMapper.readValue(
                    output.readValue(), AlertaFraudeGeradoEvent.class
            );
            assertThat(alerta.motivos()).contains("VOLUME_ECOMMERCE_ACIMA_DE_2000");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Test
    void shouldTriggerForPosChipInDifferentCities() {
        try (TopologyTestDriver driver = createDriver()) {
            TestInputTopic<String, String> input = driver.createInputTopic(
                    "transacoes", new StringSerializer(), new StringSerializer()
            );
            TestOutputTopic<String, String> output = driver.createOutputTopic(
                    "alertas-fraude", new StringDeserializer(), new StringDeserializer()
            );
            Instant start = Instant.parse("2026-01-01T00:00:00Z");

            enviar(input, eventoComCidade(1, CanalTransacao.POS_CHIP, "São Paulo"), start);
            enviar(input, eventoComCidade(2, CanalTransacao.POS_CHIP, "Rio de Janeiro"), start.plusSeconds(1));

            assertThat(output.isEmpty()).isFalse();
            AlertaFraudeGeradoEvent alerta = objectMapper.readValue(
                    output.readValue(), AlertaFraudeGeradoEvent.class
            );
            assertThat(alerta.motivos()).contains("POS_CHIP_EM_CIDADES_DIFERENTES");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private TopologyTestDriver createDriver() {
        StreamsBuilder builder = new StreamsBuilder();
        new FraudeStreamsTopology().transacoesFraudeStream(builder, objectMapper);
        Properties properties = new Properties();
        properties.put(StreamsConfig.APPLICATION_ID_CONFIG, "fraude-test");
        properties.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        properties.put(StreamsConfig.DEFAULT_KEY_SERDE_CLASS_CONFIG, Serdes.StringSerde.class);
        properties.put(StreamsConfig.DEFAULT_VALUE_SERDE_CLASS_CONFIG, Serdes.StringSerde.class);
        return new TopologyTestDriver(builder.build(), properties);
    }

    private void enviar(TestInputTopic<String, String> input, TransacaoRegistradaEvent event, Instant timestamp) {
        try {
            input.pipeInput(event.usuarioId(), objectMapper.writeValueAsString(event), timestamp);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private TransacaoRegistradaEvent evento(int index, CanalTransacao canal) {
        return eventoComValor(index, canal, "São Paulo", "10.00");
    }

    private TransacaoRegistradaEvent eventoComCidade(
            int index, CanalTransacao canal, String cidade
    ) {
        return eventoComValor(index, canal, cidade, "10.00");
    }

    private TransacaoRegistradaEvent eventoComValor(
            int index, CanalTransacao canal, String cidade, String valor
    ) {
        Instant instante = Instant.parse("2026-01-01T00:00:00Z").plusSeconds(index);
        return new TransacaoRegistradaEvent(
                UUID.randomUUID(), "tx-" + index, "usuario-1", "token-1", "1234", "VISA",
                new BigDecimal(valor), "BRL", 1,
                StatusTransacao.APROVADA,
                new Estabelecimento("Loja", "5411", cidade, "SP", "BR"),
                canal, "192.0.2.1", instante, instante, "corr", null, 1
        );
    }
}
