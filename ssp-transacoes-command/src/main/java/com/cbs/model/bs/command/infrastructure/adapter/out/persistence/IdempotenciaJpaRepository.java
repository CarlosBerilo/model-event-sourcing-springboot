package com.cbs.model.bs.command.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdempotenciaJpaRepository extends JpaRepository<IdempotenciaEntity, UUID> {
    Optional<IdempotenciaEntity> findByUsuarioIdAndChaveHash(String usuarioId, String chaveHash);
}
