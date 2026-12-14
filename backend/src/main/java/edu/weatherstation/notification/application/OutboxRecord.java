package edu.weatherstation.notification.application;

import java.time.Instant;
import java.util.UUID;

public record OutboxRecord(UUID id, String eventType, UUID aggregateId, Instant occurredAt, int attempts) {
}
