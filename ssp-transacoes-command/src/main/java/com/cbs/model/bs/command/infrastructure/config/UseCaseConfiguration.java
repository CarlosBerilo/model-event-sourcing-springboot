package com.cbs.model.bs.command.infrastructure.config;

import com.cbs.model.bs.command.application.AlterarStatusTransacaoService;
import com.cbs.model.bs.command.application.RegistrarTransacaoService;
import com.cbs.model.bs.command.application.port.AlterarStatusTransacaoUseCase;
import com.cbs.model.bs.command.application.port.BloqueioUsuarioPort;
import com.cbs.model.bs.command.application.port.IdempotenciaPort;
import com.cbs.model.bs.command.application.port.OutboxRepositoryPort;
import com.cbs.model.bs.command.application.port.RegistrarTransacaoUseCase;
import com.cbs.model.bs.command.application.port.TransacaoRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UseCaseConfiguration {
    @Bean
    RegistrarTransacaoUseCase registrarTransacaoUseCase(
            TransacaoRepositoryPort transacaoRepository,
            IdempotenciaPort idempotencia,
            BloqueioUsuarioPort bloqueioUsuario,
            OutboxRepositoryPort outboxRepository
    ) {
        return new RegistrarTransacaoService(transacaoRepository, idempotencia, bloqueioUsuario, outboxRepository);
    }

    @Bean
    AlterarStatusTransacaoUseCase alterarStatusTransacaoUseCase(
            TransacaoRepositoryPort transacaoRepository,
            OutboxRepositoryPort outboxRepository
    ) {
        return new AlterarStatusTransacaoService(transacaoRepository, outboxRepository);
    }
}
