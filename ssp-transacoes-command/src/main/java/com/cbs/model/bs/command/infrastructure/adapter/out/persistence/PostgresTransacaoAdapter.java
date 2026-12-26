package com.cbs.model.bs.command.infrastructure.adapter.out.persistence;

import com.cbs.model.bs.command.application.exception.ConflitoIdempotenciaException;
import com.cbs.model.bs.command.application.port.IdempotenciaPort;
import com.cbs.model.bs.command.application.port.OutboxRepositoryPort;
import com.cbs.model.bs.command.application.port.TransacaoRepositoryPort;
import com.cbs.model.bs.command.application.OutboxMessage;
import com.cbs.model.bs.command.application.RegistrarTransacaoResponse;
import com.cbs.model.bs.events.Transacao;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PostgresTransacaoAdapter implements TransacaoRepositoryPort, IdempotenciaPort, OutboxRepositoryPort {
    private final TransacaoJpaRepository transacaoRepository;
    private final IdempotenciaJpaRepository idempotenciaRepository;
    private final OutboxJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    public PostgresTransacaoAdapter(
            TransacaoJpaRepository transacaoRepository,
            IdempotenciaJpaRepository idempotenciaRepository,
            OutboxJpaRepository outboxRepository,
            ObjectMapper objectMapper
    ) {
        this.transacaoRepository = transacaoRepository;
        this.idempotenciaRepository = idempotenciaRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<Transacao> buscarPorId(String transacaoId) {
        return transacaoRepository.findById(transacaoId).map(entity -> readJson(entity.getTransacaoJson(), Transacao.class));
    }

    @Override
    public void salvar(Transacao transacao) {
        TransacaoEntity entity = transacaoRepository.findById(transacao.id())
                .orElseGet(() -> new TransacaoEntity(
                        transacao.id(), transacao.usuarioId(), transacao.status().name(),
                        writeJson(transacao), Instant.now()
                ));
        entity.atualizar(transacao.usuarioId(), transacao.status().name(), writeJson(transacao));
        transacaoRepository.save(entity);
    }

    @Override
    public Optional<RegistrarTransacaoResponse> buscarResposta(
            String usuarioId, String chave, Transacao transacao
    ) {
        entityManager.createNativeQuery(
                        "select pg_advisory_xact_lock(hashtextextended(:lockKey, 0))"
                )
                .setParameter("lockKey", sha256(usuarioId + ":" + chave))
                .getSingleResult();
        return idempotenciaRepository.findByUsuarioIdAndChaveHash(usuarioId, sha256(chave))
                .map(entity -> {
                    if (!entity.getPayloadHash().equals(sha256(writeJson(transacao)))) {
                        throw new ConflitoIdempotenciaException();
                    }
                    return readJson(entity.getRespostaJson(), RegistrarTransacaoResponse.class);
                });
    }

    @Override
    public void salvar(
            String usuarioId, String chave, Transacao transacao, RegistrarTransacaoResponse resposta
    ) {
        idempotenciaRepository.save(new IdempotenciaEntity(
                UUID.randomUUID(), usuarioId, sha256(chave), sha256(writeJson(transacao)),
                writeJson(resposta), Instant.now()
        ));
    }

    @Override
    public void salvar(OutboxMessage mensagem) {
        outboxRepository.save(new OutboxEventEntity(
                "Transacao", mensagem.aggregateId(), mensagem.eventType(), mensagem.topic(),
                mensagem.partitionKey(), writeJson(mensagem.payload()), mensagem.createdAt()
        ));
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Não foi possível serializar o dado persistido", exception);
        }
    }

    private <T> T readJson(String value, Class<T> targetType) {
        try {
            return objectMapper.readValue(value, targetType);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Não foi possível ler o dado persistido", exception);
        }
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível nesta JVM", exception);
        }
    }
}
