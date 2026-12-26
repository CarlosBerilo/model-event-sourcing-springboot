package com.cbs.model.bs.query.application;

import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.AlertaFraudeDocument;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.AlertaFraudeMongoRepository;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.UsuarioProjecaoDocument;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.UsuarioProjecaoMongoRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class ConsultaService {
    private final UsuarioProjecaoMongoRepository usuarioRepository;
    private final AlertaFraudeMongoRepository alertaRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ConsultaService(
            UsuarioProjecaoMongoRepository usuarioRepository,
            AlertaFraudeMongoRepository alertaRepository,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.usuarioRepository = usuarioRepository;
        this.alertaRepository = alertaRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public UsuarioExtratoResponse consultarUsuario(String usuarioId) {
        String cacheKey = "query:usuario:" + usuarioId;
        String statusBloqueio = Boolean.TRUE.equals(redisTemplate.hasKey("fraude:bloqueio:" + usuarioId))
                ? "BLOQUEADO" : "ATIVO";
        String cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            try {
                UsuarioExtratoResponse cachedResponse = lerCache(cached);
                if (statusBloqueio.equals(cachedResponse.statusBloqueio())) {
                    return cachedResponse;
                }
            } catch (IllegalStateException exception) {
                redisTemplate.delete(cacheKey);
            }
        }
        UsuarioProjecaoDocument document = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ProjecaoNaoEncontradaException("Usuário", usuarioId));
        UsuarioExtratoResponse response = new UsuarioExtratoResponse(
                document.getUsuarioId(), document.getCartoesMascara(), statusBloqueio,
                document.getVolumeTotal(), document.getQuantidadeTransacoes(), document.getUltimaTransacaoEm(),
                document.getTransacoes(), document.getAlertas(), document.getUltimaAtualizacao()
        );
        redisTemplate.opsForValue().set(cacheKey, escreverCache(response), Duration.ofSeconds(30));
        return response;
    }

    public PaginaResponse<AlertaResponse> consultarAlertas(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page deve ser não negativo e size deve estar entre 1 e 100");
        }
        Page<AlertaFraudeDocument> result = alertaRepository.findAll(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "dataHoraGeracao"))
        );
        return new PaginaResponse<>(
                result.getContent().stream().map(this::paraResposta).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()
        );
    }

    public AlertaResponse consultarAlerta(String alertaId) {
        return alertaRepository.findById(alertaId)
                .map(this::paraResposta)
                .orElseThrow(() -> new ProjecaoNaoEncontradaException("Alerta", alertaId));
    }

    private AlertaResponse paraResposta(AlertaFraudeDocument document) {
        return new AlertaResponse(
                document.alertaId(), document.usuarioId(), document.transacoesId(),
                document.quantidadeTransacoes(), document.valorTotalAcumulado(), document.motivos(),
                document.janelaInicio(), document.janelaFim(), document.dataHoraGeracao()
        );
    }

    private String escreverCache(UsuarioExtratoResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Resposta da consulta não pôde ser cacheada", exception);
        }
    }

    private UsuarioExtratoResponse lerCache(String cached) {
        try {
            return objectMapper.readValue(cached, UsuarioExtratoResponse.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cache de consulta contém conteúdo inválido", exception);
        }
    }
}
