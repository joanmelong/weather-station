package edu.weatherstation.notification.application;

import java.time.Instant;
import java.util.UUID;

import edu.weatherstation.history.application.MeasurementView;

public record MeasurementNotification(UUID eventId, Instant occurredAt, MeasurementView measurement) {
}
