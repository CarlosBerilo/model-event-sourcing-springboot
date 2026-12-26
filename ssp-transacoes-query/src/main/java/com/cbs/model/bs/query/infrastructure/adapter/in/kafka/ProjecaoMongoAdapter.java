package com.cbs.model.bs.query.infrastructure.adapter.in.kafka;

import com.cbs.model.bs.events.AlertaFraudeGeradoEvent;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;
import com.cbs.model.bs.events.TransacaoStatusAlteradoEvent;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.AlertaFraudeDocument;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.AlertaFraudeMongoRepository;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.AlertaResumoDocument;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.TransacaoResumoDocument;
import com.cbs.model.bs.query.infrastructure.adapter.out.mongo.UsuarioProjecaoDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class ProjecaoMongoAdapter {
    private final MongoTemplate mongoTemplate;
    private final AlertaFraudeMongoRepository alertaRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ProjecaoMongoAdapter(
            MongoTemplate mongoTemplate,
            AlertaFraudeMongoRepository alertaRepository,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.mongoTemplate = mongoTemplate;
        this.alertaRepository = alertaRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void projetarTransacao(TransacaoRegistradaEvent event) {
        String eventId = event.eventoId().toString();
        TransacaoResumoDocument transacao = new TransacaoResumoDocument(
                event.transacaoId(), event.valor(), event.moeda(), event.status(), event.canal().name(),
                event.estabelecimento().nome(), event.estabelecimento().cidade(),
                mascararCartao(event.bandeira(), event.cartaoUltimosQuatroDigitos()),
                event.dataHoraNegocio()
        );
        Query updateQuery = Query.query(Criteria.where("_id").is(event.usuarioId())
                .and("eventosProcessados").ne(eventId));
        Update update = new Update()
                .addToSet("eventosProcessados", eventId)
                .addToSet("cartoesMascara", transacao.cartaoMascarado())
                .inc("quantidadeTransacoes", 1)
                .inc("volumeTotal", event.valor())
                .max("ultimaTransacaoEm", event.dataHoraNegocio())
                .set("ultimaAtualizacao", Instant.now())
                .setOnInsert("statusBloqueio", "ATIVO")
                .push("transacoes").each(transacao);

        if (!atualizarOuCriar(event.usuarioId(), eventId, updateQuery, update, transacao, null)) {
            return;
        }
        invalidarCache(event.usuarioId());
    }

    public void projetarAlteracaoStatus(TransacaoStatusAlteradoEvent event) {
        String eventId = event.eventoId().toString();
        Query query = Query.query(Criteria.where("_id").is(event.usuarioId())
                .and("transacoes.transacaoId").is(event.transacaoId())
                .and("eventosProcessados").ne(eventId));
        Update update = new Update()
                .addToSet("eventosProcessados", eventId)
                .set("transacoes.$.status", event.statusNovo())
                .set("ultimaAtualizacao", Instant.now());
        var result = mongoTemplate.updateFirst(query, update, UsuarioProjecaoDocument.class);
        if (result.getMatchedCount() == 0) {
            if (mongoTemplate.exists(Query.query(Criteria.where("_id").is(event.usuarioId())
                    .and("eventosProcessados").is(eventId)), UsuarioProjecaoDocument.class)) {
                return;
            }
            throw new IllegalStateException("Projeção da transação ainda não existe; o evento será reprocessado");
        }
        invalidarCache(event.usuarioId());
    }

    public void projetarAlerta(AlertaFraudeGeradoEvent event) {
        alertaRepository.findById(event.alertaId()).or(() -> alertaRepository.findByEventoId(event.eventoId().toString()))
                .orElseGet(() -> alertaRepository.save(new AlertaFraudeDocument(
                        event.alertaId(), event.eventoId().toString(), event.usuarioId(), event.transacoesId(),
                        event.quantidadeTransacoes(), event.valorTotalAcumulado(), event.motivos(),
                        event.janelaInicio(), event.janelaFim(), event.dataHoraGeracao()
                )));

        String eventId = event.eventoId().toString();
        AlertaResumoDocument alertaResumo = new AlertaResumoDocument(
                event.alertaId(), event.quantidadeTransacoes(), event.valorTotalAcumulado(),
                event.motivos(), event.dataHoraGeracao()
        );
        Query updateQuery = Query.query(Criteria.where("_id").is(event.usuarioId())
                .and("eventosProcessados").ne(eventId));
        Update update = new Update()
                .addToSet("eventosProcessados", eventId)
                .set("ultimaAtualizacao", Instant.now())
                .set("statusBloqueio", "BLOQUEADO")
                .push("alertas").each(alertaResumo);
        if (atualizarOuCriar(event.usuarioId(), eventId, updateQuery, update, null, alertaResumo)) {
            invalidarCache(event.usuarioId());
        }
    }

    private boolean atualizarOuCriar(
            String usuarioId,
            String eventId,
            Query updateQuery,
            Update update,
            TransacaoResumoDocument transacao,
            AlertaResumoDocument alerta
    ) {
        var result = mongoTemplate.updateFirst(updateQuery, update, UsuarioProjecaoDocument.class);
        if (result.getMatchedCount() > 0) {
            return true;
        }
        if (mongoTemplate.exists(Query.query(Criteria.where("_id").is(usuarioId)
                .and("eventosProcessados").is(eventId)), UsuarioProjecaoDocument.class)) {
            return false;
        }
        try {
            UsuarioProjecaoDocument document = new UsuarioProjecaoDocument(usuarioId);
            if (transacao != null) {
                document.iniciarComTransacao(eventId, transacao);
            } else if (alerta != null) {
                document.iniciarComAlerta(eventId, alerta);
            }
            mongoTemplate.insert(document);
            return true;
        } catch (DuplicateKeyException exception) {
            var retry = mongoTemplate.updateFirst(updateQuery, update, UsuarioProjecaoDocument.class);
            if (retry.getMatchedCount() > 0) {
                return true;
            }
            if (mongoTemplate.exists(Query.query(Criteria.where("_id").is(usuarioId)
                    .and("eventosProcessados").is(eventId)), UsuarioProjecaoDocument.class)) {
                return false;
            }
            throw exception;
        }
    }

    private void invalidarCache(String usuarioId) {
        redisTemplate.delete("query:usuario:" + usuarioId);
    }

    private String mascararCartao(String bandeira, String ultimosQuatroDigitos) {
        if (bandeira == null || ultimosQuatroDigitos == null || !ultimosQuatroDigitos.matches("\\d{4}")) {
            return "CARTAO TOKENIZADO";
        }
        return bandeira + " **** " + ultimosQuatroDigitos;
    }
}
