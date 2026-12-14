package edu.weatherstation.notification.infrastructure;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import edu.weatherstation.notification.application.RealtimeFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class WebSocketRegistry {
    private static final Logger log = LoggerFactory.getLogger(WebSocketRegistry.class);
    private final ConcurrentHashMap<UUID, Set<WebSocketSession>> sessionsByDevice = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, WebSocketSession> guardedSessions = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    public WebSocketRegistry(ObjectMapper objectMapper) { this.objectMapper = objectMapper; }

    public void add(UUID deviceId, WebSocketSession session) {
        WebSocketSession guarded = new ConcurrentWebSocketSessionDecorator(session, 5_000, 64 * 1024);
        guardedSessions.put(session.getId(), guarded);
        sessionsByDevice.computeIfAbsent(deviceId, ignored -> ConcurrentHashMap.newKeySet()).add(guarded);
    }

    public void remove(UUID deviceId, WebSocketSession session) {
        if (deviceId == null) return;
        Set<WebSocketSession> sessions = sessionsByDevice.get(deviceId);
        guardedSessions.remove(session.getId());
        if (sessions != null) {
            sessions.removeIf(existing -> existing.getId().equals(session.getId()));
            if (sessions.isEmpty()) sessionsByDevice.remove(deviceId, sessions);
        }
    }

    public void publish(UUID deviceId, RealtimeFrame frame) {
        Set<WebSocketSession> sessions = sessionsByDevice.get(deviceId);
        if (sessions == null) return;
        for (WebSocketSession session : sessions) {
            try {
                send(session, frame);
            } catch (RuntimeException exception) {
                log.warn("Dropping failed WebSocket session for device {}: {}", deviceId, exception.getClass().getSimpleName());
                remove(deviceId, session);
                try { if (session.isOpen()) session.close(CloseStatus.SERVER_ERROR); }
                catch (IOException closeFailure) { log.debug("Could not close failed WebSocket session", closeFailure); }
            }
        }
    }

    public void send(WebSocketSession session, RealtimeFrame frame) {
        WebSocketSession target = guardedSessions.getOrDefault(session.getId(), session);
        if (!target.isOpen()) return;
        try {
            String json = objectMapper.writeValueAsString(frame);
            synchronized (target) { if (target.isOpen()) target.sendMessage(new TextMessage(json)); }
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize real-time message", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not send real-time message", exception);
        }
    }
}
