package edu.weatherstation.notification.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import edu.weatherstation.notification.application.MeasurementEventDispatcher;
import edu.weatherstation.notification.application.port.out.OutboxStore;

@Component
public class OutboxRelay {
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int MAX_ATTEMPTS = 10;
    private static final int BATCH_SIZE = 100;
    private final OutboxStore outbox;
    private final MeasurementEventDispatcher dispatcher;

    public OutboxRelay(OutboxStore outbox, MeasurementEventDispatcher dispatcher) {
        this.outbox = outbox;
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${weather.outbox.poll-interval-ms:1000}")
    public void publishPending() {
        for (var event : outbox.claimBatch(MAX_ATTEMPTS, BATCH_SIZE)) {
            try {
                dispatcher.dispatch(outbox.loadNotification(event));
                outbox.markPublished(event.id());
            } catch (RuntimeException exception) {
                String reason = exception.getClass().getSimpleName() + ": " + String.valueOf(exception.getMessage());
                outbox.markFailed(event.id(), MAX_ATTEMPTS, reason);
                log.warn("Outbox delivery failed: eventId={}, eventType={}, attempt={}, errorType={}",
                        event.id(), event.eventType(), event.attempts(), exception.getClass().getSimpleName());
            }
        }
    }
}
