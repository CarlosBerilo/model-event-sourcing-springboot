package com.cbs.model.bs.fraud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafkaStreams;

@SpringBootApplication
@EnableKafkaStreams
public class MsFraudeProcessorApplication {
    public static void main(String[] args) {
        SpringApplication.run(MsFraudeProcessorApplication.class, args);
    }
}
