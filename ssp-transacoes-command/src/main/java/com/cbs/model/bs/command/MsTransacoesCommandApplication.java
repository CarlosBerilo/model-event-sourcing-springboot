package com.cbs.model.bs.command;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MsTransacoesCommandApplication {
    public static void main(String[] args) {
        SpringApplication.run(MsTransacoesCommandApplication.class, args);
    }
}
