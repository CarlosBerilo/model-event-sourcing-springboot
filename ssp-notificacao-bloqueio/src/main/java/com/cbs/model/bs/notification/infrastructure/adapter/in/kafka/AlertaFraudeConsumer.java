package com.cbs.model.bs.notification.infrastructure.adapter.in.kafka;

import com.cbs.model.bs.events.AlertaFraudeGeradoEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class AlertaFraudeConsumer {
    private static final Duration BLOQUEIO_TTL = Duration.ofMinutes(15);
    private static final Duration PROCESSAMENTO_TTL = Duration.ofMinutes(30);
    private static final Duration STATUS_TTL = Duration.ofDays(1);

    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;

    public AlertaFraudeConsumer(
            ObjectMapper objectMapper, StringRedisTemplate redisTemplate
    ) {
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    @KafkaListener(topics = "alertas-fraude", groupId = "ssp-notificacao-bloqueio")
    public void processar(String payload) {
        AlertaFraudeGeradoEvent event = lerEvento(payload);
        String statusKey = "fraude:alerta:status:" + event.alertaId();
        String lockKey = "fraude:notificacao:lock:" + event.alertaId();
        Boolean lockAdquirido = redisTemplate.opsForValue().setIfAbsent(lockKey, "PROCESSING", PROCESSAMENTO_TTL);
        if (!Boolean.TRUE.equals(lockAdquirido)) {
            throw new IllegalStateException("Alerta já está sendo processado; será tentado novamente");
        }

        try {
            if (Boolean.TRUE.equals(redisTemplate.hasKey(statusKey))
                    && "PROCESSED".equals(redisTemplate.opsForValue().get(statusKey))) {
                return;
            }
            redisTemplate.opsForValue().set(statusKey, "PROCESSING", PROCESSAMENTO_TTL);
            redisTemplate.opsForValue().set(
                    "fraude:bloqueio:" + event.usuarioId(), event.alertaId(), BLOQUEIO_TTL
            );
            redisTemplate.delete("query:usuario:" + event.usuarioId());
            redisTemplate.opsForValue().set(statusKey, "PROCESSED", STATUS_TTL);
        } catch (RuntimeException exception) {
            redisTemplate.opsForValue().set(statusKey, "FAILED", STATUS_TTL);
            throw exception;
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    private AlertaFraudeGeradoEvent lerEvento(String payload) {
        try {
            AlertaFraudeGeradoEvent event = objectMapper.readValue(payload, AlertaFraudeGeradoEvent.class);
            if (event.alertaId() == null || event.usuarioId() == null) {
                throw new IllegalArgumentException("Alerta sem identificador ou usuário");
            }
            return event;
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Mensagem Kafka de alerta inválida", exception);
        }
    }
}
