package edu.weatherstation.notification.application;

import java.time.Instant;
import java.util.UUID;

import edu.weatherstation.history.application.MeasurementView;

public record RealtimeFrame(String type, UUID eventId, Instant occurredAt, MeasurementView measurement,
                            UUID nextCursor, Boolean moreAvailable, UUID deviceId, String code, String message) {
    public static RealtimeFrame connected(UUID deviceId) {
        return new RealtimeFrame("connected", null, null, null, null, null, deviceId, null, null);
    }
    public static RealtimeFrame measurement(MeasurementNotification event) {
        return new RealtimeFrame("measurement.created", event.eventId(), event.occurredAt(), event.measurement(),
                null, null, null, null, null);
    }
    public static RealtimeFrame resume(ReplayPage page) {
        return new RealtimeFrame("resume.completed", null, null, null, page.nextCursor(), page.moreAvailable(), null, null, null);
    }
    public static RealtimeFrame error(String code, String message) {
        return new RealtimeFrame("error", null, null, null, null, null, null, code, message);
    }
}
