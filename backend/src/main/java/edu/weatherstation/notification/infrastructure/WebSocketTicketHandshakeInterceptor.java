package edu.weatherstation.notification.infrastructure;

import java.util.Arrays;
import java.util.Map;

import edu.weatherstation.notification.application.WebSocketTicket;
import edu.weatherstation.notification.application.WebSocketTicketService;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

@Component
public class WebSocketTicketHandshakeInterceptor implements HandshakeInterceptor {
    private static final String DEVICE_ID = "weatherStation.deviceId";
    private static final String USERNAME = "weatherStation.username";
    private static final String INCLUDE_ALL = "weatherStation.includeAllOwners";
    private final WebSocketTicketService tickets;

    public WebSocketTicketHandshakeInterceptor(WebSocketTicketService tickets) { this.tickets = tickets; }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
            Map<String, Object> attributes) {
        var protocolHeaders = request.getHeaders().get("Sec-WebSocket-Protocol");
        String protocols = protocolHeaders == null ? null : String.join(",", protocolHeaders);
        if (protocols == null) return false;
        String ticketToken = Arrays.stream(protocols.split(","))
                .map(String::trim).filter(value -> value.startsWith("ticket."))
                .map(value -> value.substring("ticket.".length())).findFirst().orElse(null);
        if (ticketToken == null || ticketToken.isBlank()) return false;
        WebSocketTicket ticket = tickets.consume(ticketToken);
        if (ticket == null) return false;
        attributes.put(DEVICE_ID, ticket.deviceId());
        attributes.put(USERNAME, ticket.username());
        attributes.put(INCLUDE_ALL, ticket.includeAllOwners());
        return true;
    }

    @Override public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
            Exception exception) { }

    public static String deviceIdAttribute() { return DEVICE_ID; }
    public static String usernameAttribute() { return USERNAME; }
    public static String includeAllOwnersAttribute() { return INCLUDE_ALL; }
}
