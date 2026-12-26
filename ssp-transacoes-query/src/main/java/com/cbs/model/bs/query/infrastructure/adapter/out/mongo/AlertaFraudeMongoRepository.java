package com.cbs.model.bs.query.infrastructure.adapter.out.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface AlertaFraudeMongoRepository extends MongoRepository<AlertaFraudeDocument, String> {
    Optional<AlertaFraudeDocument> findByEventoId(String eventoId);
}
