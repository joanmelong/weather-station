package edu.weatherstation.notification.application;

import java.time.Instant;
import java.util.UUID;

public record WebSocketTicket(String token, UUID deviceId, String username, boolean includeAllOwners, Instant expiresAt) {
}
