package com.cbs.model.bs.command.application;

import java.time.Instant;

public record OutboxMessage(
        String aggregateId,
        String eventType,
        String topic,
        String partitionKey,
        Object payload,
        Instant createdAt
) {
}
