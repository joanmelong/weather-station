package edu.weatherstation.device.application;

import java.time.Instant;
import java.util.UUID;

public record DeviceView(UUID id, String externalId, String name, String status, Instant createdAt,
                         Instant activatedAt, Instant revokedAt, boolean globalSubscription) {
}
