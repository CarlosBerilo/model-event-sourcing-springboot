package com.cbs.model.bs.fraud.infrastructure.config;

import com.cbs.model.bs.events.AlertaFraudeGeradoEvent;
import com.cbs.model.bs.events.CanalTransacao;
import com.cbs.model.bs.events.StatusTransacao;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;
import com.cbs.model.bs.fraud.domain.AgregadoFraude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.SlidingWindows;
import org.apache.kafka.streams.kstream.ValueTransformerWithKey;
import org.apache.kafka.streams.kstream.ValueTransformerWithKeySupplier;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.Stores;
import org.apache.kafka.streams.state.WindowStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaStreamsDefaultConfiguration;
import org.springframework.kafka.config.KafkaStreamsConfiguration;
import org.springframework.kafka.config.TopicBuilder;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.apache.kafka.streams.StreamsConfig.APPLICATION_ID_CONFIG;
import static org.apache.kafka.streams.StreamsConfig.BOOTSTRAP_SERVERS_CONFIG;
import static org.apache.kafka.streams.StreamsConfig.DEFAULT_KEY_SERDE_CLASS_CONFIG;
import static org.apache.kafka.streams.StreamsConfig.DEFAULT_VALUE_SERDE_CLASS_CONFIG;
import static org.apache.kafka.streams.StreamsConfig.PROCESSING_GUARANTEE_CONFIG;
import static org.apache.kafka.streams.StreamsConfig.STATE_DIR_CONFIG;

@Configuration
public class FraudeStreamsTopology {
    private static final String ALERTA_STORE = "alerta-emitido-por-usuario";

    @Bean(name = KafkaStreamsDefaultConfiguration.DEFAULT_STREAMS_CONFIG_BEAN_NAME)
    KafkaStreamsConfiguration kafkaStreamsConfiguration(
            @Value("${spring.kafka.bootstrap-servers:localhost:9092}") String bootstrapServers,
            @Value("${KAFKA_STREAMS_STATE_DIR:/tmp/kafka-streams}") String stateDir
    ) {
        return new KafkaStreamsConfiguration(Map.of(
                APPLICATION_ID_CONFIG, "ssp-fraude-processor",
                BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                DEFAULT_KEY_SERDE_CLASS_CONFIG, Serdes.StringSerde.class,
                DEFAULT_VALUE_SERDE_CLASS_CONFIG, Serdes.StringSerde.class,
                PROCESSING_GUARANTEE_CONFIG, "exactly_once_v2",
                STATE_DIR_CONFIG, stateDir
        ));
    }

    @Bean
    NewTopic alertasFraudeTopic() {
        return TopicBuilder.name("alertas-fraude").partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic transacoesDltTopic() {
        return TopicBuilder.name("transacoes-dlt").partitions(3).replicas(1).build();
    }

    @Bean
    KStream<String, String> transacoesFraudeStream(StreamsBuilder builder, ObjectMapper objectMapper) {
        Serde<AgregadoFraude> agregadoSerde = jsonSerde(objectMapper, AgregadoFraude.class);
        KStream<String, String> fonte = builder.stream("transacoes", Consumed.with(Serdes.String(), Serdes.String()));
        fonte.filter((key, value) -> !eventoValido(value, objectMapper))
                .to("transacoes-dlt");

        var eventosValidos = fonte
                .filter((key, value) -> eventoValido(value, objectMapper))
                .mapValues(value -> lerEvento(value, objectMapper))
                .filter((key, event) ->
                        event.canal() != CanalTransacao.RECORRENTE
                                && (event.status() == StatusTransacao.APROVADA
                                || event.status() == StatusTransacao.NEGADA));

        var agregados = eventosValidos
                .groupByKey(Grouped.with(Serdes.String(), jsonSerde(objectMapper, TransacaoRegistradaEvent.class)))
                .windowedBy(SlidingWindows.ofTimeDifferenceAndGrace(Duration.ofMinutes(1), Duration.ofSeconds(5)))
                .aggregate(
                        AgregadoFraude::vazio,
                        (usuarioId, evento, agregado) -> agregado.adicionar(evento),
                        Materialized.<String, AgregadoFraude, WindowStore<Bytes, byte[]>>as("fraude-window-store")
                                .withKeySerde(Serdes.String())
                                .withValueSerde(agregadoSerde)
                )
                .toStream();

        builder.addStateStore(Stores.keyValueStoreBuilder(
                Stores.persistentKeyValueStore(ALERTA_STORE), Serdes.String(), Serdes.Long()
        ));

        KStream<String, String> alertas = agregados
                .transformValues((ValueTransformerWithKeySupplier<Windowed<String>, AgregadoFraude, AlertaFraudeGeradoEvent>)
                        AntiFloodTransformer::new, ALERTA_STORE)
                .filter((window, alert) -> alert != null)
                .selectKey((window, alert) -> alert.usuarioId())
                .mapValues((usuarioId, alert) -> json(alert, objectMapper));
        alertas.to("alertas-fraude");
        return alertas;
    }

    private boolean eventoValido(String json, ObjectMapper mapper) {
        if (json == null) {
            return false;
        }
        try {
            TransacaoRegistradaEvent event = mapper.readValue(json, TransacaoRegistradaEvent.class);
            return event.eventoId() != null
                    && event.transacaoId() != null
                    && event.usuarioId() != null
                    && event.status() != null
                    && event.canal() != null
                    && event.estabelecimento() != null
                    && event.valor() != null
                    && event.dataHoraNegocio() != null
                    && event.schemaVersion() == 1;
        } catch (IOException exception) {
            return false;
        }
    }

    private TransacaoRegistradaEvent lerEvento(String json, ObjectMapper mapper) {
        try {
            return mapper.readValue(json, TransacaoRegistradaEvent.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Evento validado não pôde ser desserializado", exception);
        }
    }

    private String json(Object value, ObjectMapper mapper) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Alerta não pôde ser serializado", exception);
        }
    }

    private <T> Serde<T> jsonSerde(ObjectMapper mapper, Class<T> targetType) {
        Serializer<T> serializer = (topic, value) -> {
            try {
                return mapper.writeValueAsBytes(value);
            } catch (JsonProcessingException exception) {
                throw new IllegalStateException("Valor Kafka não pôde ser serializado", exception);
            }
        };
        Deserializer<T> deserializer = (topic, bytes) -> {
            try {
                return mapper.readValue(bytes, targetType);
            } catch (IOException exception) {
                throw new IllegalStateException("Valor Kafka não pôde ser desserializado", exception);
            }
        };
        return Serdes.serdeFrom(serializer, deserializer);
    }

    private static class AntiFloodTransformer
            implements ValueTransformerWithKey<Windowed<String>, AgregadoFraude, AlertaFraudeGeradoEvent> {
        private KeyValueStore<String, Long> ultimoAlertaPorUsuario;

        @Override
        @SuppressWarnings("unchecked")
        public void init(org.apache.kafka.streams.processor.ProcessorContext context) {
            ultimoAlertaPorUsuario = (KeyValueStore<String, Long>) context.getStateStore(ALERTA_STORE);
        }

        @Override
        public AlertaFraudeGeradoEvent transform(Windowed<String> key, AgregadoFraude agregado) {
            if (!agregado.alertaEmitido()) {
                return null;
            }
            Long ultimoAlerta = ultimoAlertaPorUsuario.get(key.key());
            long referencia = agregado.janelaFim().toEpochMilli();
            if (ultimoAlerta != null && referencia - ultimoAlerta < Duration.ofMinutes(1).toMillis()) {
                return null;
            }
            ultimoAlertaPorUsuario.put(key.key(), referencia);
            return agregado.gerarAlerta(
                    key.key(),
                    Instant.ofEpochMilli(key.window().start()),
                    Instant.ofEpochMilli(key.window().end())
            );
        }

        @Override
        public void close() {
        }
    }
}
