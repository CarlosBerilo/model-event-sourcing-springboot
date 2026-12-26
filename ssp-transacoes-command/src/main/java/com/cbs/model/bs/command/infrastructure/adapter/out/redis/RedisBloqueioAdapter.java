package com.cbs.model.bs.command.infrastructure.adapter.out.redis;

import com.cbs.model.bs.command.application.port.BloqueioUsuarioPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisBloqueioAdapter implements BloqueioUsuarioPort {
    private final StringRedisTemplate redisTemplate;

    public RedisBloqueioAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean estaBloqueado(String usuarioId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey("fraude:bloqueio:" + usuarioId));
    }
}
