package edu.weatherstation.notification.application;

import java.time.Instant;

public record OutboxStatus(long pending, long failed, Instant oldestPendingAt) {
}
