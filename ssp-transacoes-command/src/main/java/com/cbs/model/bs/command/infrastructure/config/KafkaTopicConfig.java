package com.cbs.model.bs.command.infrastructure.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {
    @Bean
    NewTopic transacoesTopic() {
        return TopicBuilder.name("transacoes").partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic transacoesAtualizadasTopic() {
        return TopicBuilder.name("transacoes-atualizadas").partitions(3).replicas(1).build();
    }
}
