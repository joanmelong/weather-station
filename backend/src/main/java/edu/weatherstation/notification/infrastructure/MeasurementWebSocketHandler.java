package edu.weatherstation.notification.infrastructure;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import edu.weatherstation.notification.application.RealtimeFrame;
import edu.weatherstation.notification.application.RealtimeReplayService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class MeasurementWebSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(MeasurementWebSocketHandler.class);
    private static final int REPLAY_BATCH_SIZE = 100;
    private final WebSocketRegistry registry;
    private final RealtimeReplayService replay;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, MessageWindow> messageWindows = new ConcurrentHashMap<>();

    public MeasurementWebSocketHandler(WebSocketRegistry registry, RealtimeReplayService replay, ObjectMapper objectMapper) {
        this.registry = registry;
        this.replay = replay;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        UUID deviceId = (UUID) session.getAttributes().get(WebSocketTicketHandshakeInterceptor.deviceIdAttribute());
        if (deviceId == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        registry.add(deviceId, session);
        messageWindows.put(session.getId(), new MessageWindow(System.currentTimeMillis()));
        registry.send(session, RealtimeFrame.connected(deviceId));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        UUID deviceId = (UUID) session.getAttributes().get(WebSocketTicketHandshakeInterceptor.deviceIdAttribute());
        String username = (String) session.getAttributes().get(WebSocketTicketHandshakeInterceptor.usernameAttribute());
        boolean includeAll = Boolean.TRUE.equals(session.getAttributes().get(WebSocketTicketHandshakeInterceptor.includeAllOwnersAttribute()));
        try {
            if (!allowMessage(session.getId(), System.currentTimeMillis())) {
                registry.send(session, RealtimeFrame.error("RATE_LIMITED", "WebSocket resume limit is 30 messages per minute"));
                session.close(CloseStatus.POLICY_VIOLATION);
                return;
            }
            if (message.getPayloadLength() > 8 * 1024) {
                registry.send(session, RealtimeFrame.error("MESSAGE_TOO_LARGE", "Resume messages are limited to 8 KiB"));
                return;
            }
            JsonNode request = objectMapper.readTree(message.getPayload());
            if (!"resume".equals(request.path("type").asText())) {
                registry.send(session, RealtimeFrame.error("UNKNOWN_MESSAGE", "Only resume messages are supported"));
                return;
            }
            UUID after = request.hasNonNull("lastEventId") ? UUID.fromString(request.get("lastEventId").asText()) : null;
            var page = replay.replay(deviceId, username, includeAll, after, REPLAY_BATCH_SIZE);
            for (var event : page.events()) registry.send(session, RealtimeFrame.measurement(event));
            registry.send(session, RealtimeFrame.resume(page));
        } catch (Exception exception) {
            log.info("WebSocket resume request rejected for device {}: {}", deviceId, exception.getClass().getSimpleName());
            registry.send(session, RealtimeFrame.error("RESUME_FAILED", "Could not resume updates; use the REST history API"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.remove((UUID) session.getAttributes().get(WebSocketTicketHandshakeInterceptor.deviceIdAttribute()), session);
        messageWindows.remove(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        registry.remove((UUID) session.getAttributes().get(WebSocketTicketHandshakeInterceptor.deviceIdAttribute()), session);
        messageWindows.remove(session.getId());
        if (session.isOpen()) session.close(CloseStatus.SERVER_ERROR);
    }

    private boolean allowMessage(String sessionId, long now) {
        MessageWindow window = messageWindows.computeIfAbsent(sessionId, ignored -> new MessageWindow(now));
        synchronized (window) {
            if (now - window.startedAt >= 60_000) {
                window.startedAt = now;
                window.messages = 0;
            }
            return ++window.messages <= 30;
        }
    }

    private static final class MessageWindow {
        private long startedAt;
        private int messages;
        private MessageWindow(long startedAt) { this.startedAt = startedAt; }
    }
}
