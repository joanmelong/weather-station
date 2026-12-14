package edu.weatherstation.notification.application;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import edu.weatherstation.device.application.DeviceService;
import org.springframework.stereotype.Service;

@Service
public class WebSocketTicketService {
    private static final long VALIDITY_SECONDS = 60;
    private static final int MAX_TICKETS = 10_000;
    private final DeviceService devices;
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<String, WebSocketTicket> tickets = new ConcurrentHashMap<>();

    public WebSocketTicketService(DeviceService devices) { this.devices = devices; }

    public WebSocketTicket issue(UUID deviceId, String username, boolean includeAllOwners) {
        var device = devices.get(deviceId, username, includeAllOwners);
        if (!"ACTIVE".equals(device.status()) || !device.globalSubscription())
            throw new IllegalArgumentException("Device must be active and globally subscribed before connecting");
        Instant now = Instant.now();
        tickets.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        if (tickets.size() >= MAX_TICKETS) throw new IllegalStateException("Too many pending WebSocket tickets");
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        WebSocketTicket ticket = new WebSocketTicket(token, deviceId, username, includeAllOwners, now.plusSeconds(VALIDITY_SECONDS));
        tickets.put(token, ticket);
        return ticket;
    }

    public WebSocketTicket consume(String token) {
        WebSocketTicket ticket = tickets.remove(token);
        if (ticket == null || !ticket.expiresAt().isAfter(Instant.now())) return null;
        try {
            var device = devices.get(ticket.deviceId(), ticket.username(), ticket.includeAllOwners());
            return "ACTIVE".equals(device.status()) && device.globalSubscription() ? ticket : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
