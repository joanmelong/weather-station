package edu.weatherstation.notification.application.port.out;

import java.util.List;
import java.util.UUID;

import edu.weatherstation.notification.application.MeasurementNotification;
import edu.weatherstation.notification.application.OutboxRecord;
import edu.weatherstation.notification.application.OutboxStatus;

public interface OutboxStore {
    List<OutboxRecord> claimBatch(int maxAttempts, int batchSize);
    MeasurementNotification loadNotification(OutboxRecord event);
    void markPublished(UUID id);
    void markFailed(UUID id, int maxAttempts, String error);
    List<MeasurementNotification> findAfter(UUID cursor, int limit);
    OutboxStatus status();
}
