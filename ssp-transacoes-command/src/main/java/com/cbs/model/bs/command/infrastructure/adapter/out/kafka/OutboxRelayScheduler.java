package com.cbs.model.bs.command.infrastructure.adapter.out.kafka;

import com.cbs.model.bs.command.infrastructure.adapter.out.persistence.OutboxEventEntity;
import com.cbs.model.bs.command.infrastructure.adapter.out.persistence.OutboxJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class OutboxRelayScheduler {
    private static final Logger log = LoggerFactory.getLogger(OutboxRelayScheduler.class);
    private static final int MAX_ATTEMPTS = 10;

    private final OutboxJpaRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxRelayScheduler(OutboxJpaRepository outboxRepository, KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publicarPendentes() {
        for (OutboxEventEntity event : outboxRepository.buscarPendentesParaPublicacao(50)) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getPartitionKey(), event.getPayload())
                        .get(10, TimeUnit.SECONDS);
                event.published(Instant.now());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                registrarFalha(event, exception);
                return;
            } catch (ExecutionException | TimeoutException exception) {
                registrarFalha(event, exception);
            }
        }
    }

    private void registrarFalha(OutboxEventEntity event, Exception exception) {
        int nextAttempt = event.getAttemptCount() + 1;
        boolean esgotado = nextAttempt >= MAX_ATTEMPTS;
        long backoffSeconds = Math.min(3600, 1L << Math.min(nextAttempt, 12));
        event.failed(exception, Instant.now().plus(Duration.ofSeconds(backoffSeconds)), esgotado);
        if (esgotado) {
            log.error("Evento de outbox esgotou as tentativas; eventoId={}", event.getId(), exception);
        } else {
            log.warn("Publicação do outbox falhou; eventoId={}, tentativa={}", event.getId(), nextAttempt);
        }
    }
}
