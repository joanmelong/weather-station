package edu.weatherstation.notification.application;

import java.util.List;
import java.util.UUID;

public record ReplayPage(List<MeasurementNotification> events, UUID nextCursor, boolean moreAvailable) {
    public ReplayPage {
        events = List.copyOf(events);
    }
}
