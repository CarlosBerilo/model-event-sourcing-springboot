package com.cbs.model.bs.fraud.domain;

import com.cbs.model.bs.events.AlertaFraudeGeradoEvent;
import com.cbs.model.bs.events.CanalTransacao;
import com.cbs.model.bs.events.TransacaoRegistradaEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record AgregadoFraude(
        int quantidadeTransacoes,
        BigDecimal valorTotalAcumulado,
        BigDecimal valorEcommerce,
        String ultimoCartaoToken,
        List<String> transacoesId,
        Set<String> cidadesPosChip,
        Map<CanalTransacao, Integer> canaisPorQuantidade,
        Instant janelaInicio,
        Instant janelaFim,
        List<String> motivos,
        boolean alertaEmitido
) {
    private static final BigDecimal LIMITE_ECOMMERCE = new BigDecimal("2000.00");

    public AgregadoFraude {
        transacoesId = List.copyOf(transacoesId);
        cidadesPosChip = Set.copyOf(cidadesPosChip);
        canaisPorQuantidade = Map.copyOf(canaisPorQuantidade);
        motivos = List.copyOf(motivos);
    }

    public static AgregadoFraude vazio() {
        return new AgregadoFraude(0, BigDecimal.ZERO, BigDecimal.ZERO, null,
                List.of(), Set.of(), Map.of(), null, null, List.of(), false);
    }

    public AgregadoFraude adicionar(TransacaoRegistradaEvent evento) {
        List<String> ids = new ArrayList<>(transacoesId);
        ids.add(evento.transacaoId());
        Set<String> cidades = new HashSet<>(cidadesPosChip);
        if (evento.canal() == CanalTransacao.POS_CHIP) {
            cidades.add(evento.estabelecimento().cidade());
        }
        Map<CanalTransacao, Integer> canais = new HashMap<>(canaisPorQuantidade);
        canais.merge(evento.canal(), 1, Integer::sum);
        BigDecimal ecommerce = valorEcommerce;
        if (evento.canal() == CanalTransacao.ECOMMERCE) {
            ecommerce = ecommerce.add(evento.valor());
        }

        Instant instanteEvento = evento.dataHoraNegocio();
        Instant inicio = janelaInicio == null || instanteEvento.isBefore(janelaInicio)
                ? instanteEvento : janelaInicio;
        Instant fim = janelaFim == null || instanteEvento.isAfter(janelaFim)
                ? instanteEvento : janelaFim;
        int quantidade = quantidadeTransacoes + 1;
        List<String> motivosAtualizados = motivosDoGatilho(quantidade, ecommerce, cidades, canais);

        return new AgregadoFraude(
                quantidade,
                valorTotalAcumulado.add(evento.valor()),
                ecommerce,
                evento.cartaoToken(),
                ids,
                cidades,
                canais,
                inicio,
                fim,
                motivosAtualizados,
                alertaEmitido || !motivosAtualizados.isEmpty()
        );
    }

    public AlertaFraudeGeradoEvent gerarAlerta(String usuarioId) {
        return gerarAlerta(usuarioId, janelaInicio, janelaFim);
    }

    public AlertaFraudeGeradoEvent gerarAlerta(
            String usuarioId, Instant inicio, Instant fim
    ) {
        return new AlertaFraudeGeradoEvent(
                UUID.randomUUID(), UUID.randomUUID().toString(), usuarioId, transacoesId,
                quantidadeTransacoes, valorTotalAcumulado, ultimoCartaoToken, motivos,
                inicio, fim, Instant.now(), 1
        );
    }

    private List<String> motivosDoGatilho(
            int quantidade, BigDecimal somaEcommerce, Set<String> cidades, Map<CanalTransacao, Integer> canais
    ) {
        List<String> result = new ArrayList<>();
        if (quantidade >= 4) {
            result.add("QUATRO_OU_MAIS_TRANSACOES");
        }
        if (somaEcommerce.compareTo(LIMITE_ECOMMERCE) > 0) {
            result.add("VOLUME_ECOMMERCE_ACIMA_DE_2000");
        }
        if (cidades.size() >= 2) {
            result.add("POS_CHIP_EM_CIDADES_DIFERENTES");
        }
        if (canais.getOrDefault(CanalTransacao.CONTACTLESS_NFC, 0) >= 4) {
            result.add("QUATRO_OU_MAIS_CONTACTLESS");
        }
        return result;
    }
}
