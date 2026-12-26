package com.cbs.model.bs.query;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

@SpringBootApplication
@EnableKafka
public class MsTransacoesQueryApplication {
    public static void main(String[] args) {
        SpringApplication.run(MsTransacoesQueryApplication.class, args);
    }
}
