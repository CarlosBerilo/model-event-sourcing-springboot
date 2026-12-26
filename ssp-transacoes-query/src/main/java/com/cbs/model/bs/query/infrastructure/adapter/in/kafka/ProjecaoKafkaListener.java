package com.cbs.model.bs.query.infrastructure.adapter.in.kafka;

import com.cbs.model.bs.events.AlertaFraudeGeradoEvent;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;
import com.cbs.model.bs.events.TransacaoStatusAlteradoEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ProjecaoKafkaListener {
    private final ObjectMapper objectMapper;
    private final ProjecaoMongoAdapter projecao;

    public ProjecaoKafkaListener(ObjectMapper objectMapper, ProjecaoMongoAdapter projecao) {
        this.objectMapper = objectMapper;
        this.projecao = projecao;
    }

    @KafkaListener(topics = "transacoes", groupId = "ssp-transacoes-query")
    public void processarTransacao(String payload) {
        projecao.projetarTransacao(ler(payload, TransacaoRegistradaEvent.class));
    }

    @KafkaListener(topics = "transacoes-atualizadas", groupId = "ssp-transacoes-query")
    public void processarStatus(String payload) {
        projecao.projetarAlteracaoStatus(ler(payload, TransacaoStatusAlteradoEvent.class));
    }

    @KafkaListener(topics = "alertas-fraude", groupId = "ssp-transacoes-query")
    public void processarAlerta(String payload) {
        projecao.projetarAlerta(ler(payload, AlertaFraudeGeradoEvent.class));
    }

    private <T> T ler(String payload, Class<T> targetType) {
        try {
            return objectMapper.readValue(payload, targetType);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Mensagem Kafka inválida para " + targetType.getSimpleName(), exception);
        }
    }
}
