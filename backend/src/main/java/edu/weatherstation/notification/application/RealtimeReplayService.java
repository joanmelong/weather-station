package edu.weatherstation.notification.application;

import java.util.ArrayList;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.device.application.DeviceService;
import edu.weatherstation.device.application.DeviceView;
import edu.weatherstation.notification.application.port.out.OutboxStore;

@Service
public class RealtimeReplayService {
    private static final int MAX_LIMIT = 200;
    private final OutboxStore outbox;
    private final DeviceService devices;

    public RealtimeReplayService(OutboxStore outbox, DeviceService devices) {
        this.outbox = outbox;
        this.devices = devices;
    }

    @Transactional(readOnly = true)
    public ReplayPage replay(UUID deviceId, String username, boolean includeAllOwners, UUID afterEventId, int limit) {
        if (limit < 1 || limit > MAX_LIMIT) throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT);
        DeviceView device = devices.get(deviceId, username, includeAllOwners);
        if (!"ACTIVE".equals(device.status()) || !device.globalSubscription())
            throw new IllegalArgumentException("Device must be active and globally subscribed to receive updates");
        if (afterEventId == null) return new ReplayPage(java.util.List.of(), null, false);
        var fetched = new ArrayList<>(outbox.findAfter(afterEventId, limit + 1));
        boolean more = fetched.size() > limit;
        if (more) fetched.removeLast();
        UUID nextCursor = fetched.isEmpty() ? afterEventId : fetched.getLast().eventId();
        return new ReplayPage(fetched, nextCursor, more);
    }
}
