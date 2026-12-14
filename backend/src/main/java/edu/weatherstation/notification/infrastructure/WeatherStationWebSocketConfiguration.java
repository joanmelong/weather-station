package edu.weatherstation.notification.infrastructure;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

@Configuration(proxyBeanMethods = false)
@EnableWebSocket
public class WeatherStationWebSocketConfiguration implements WebSocketConfigurer {
    private final MeasurementWebSocketHandler handler;
    private final WebSocketTicketHandshakeInterceptor tickets;
    private final String[] allowedOrigins;

    public WeatherStationWebSocketConfiguration(MeasurementWebSocketHandler handler,
            WebSocketTicketHandshakeInterceptor tickets,
            @Value("${weather.websocket.allowed-origins:http://localhost:3000,http://localhost:5173,http://127.0.0.1:5173}") String allowedOrigins) {
        this.handler = handler;
        this.tickets = tickets;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(value -> !value.isBlank()).toArray(String[]::new);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        var handshake = new DefaultHandshakeHandler();
        handshake.setSupportedProtocols("weather-station.v1");
        registry.addHandler(handler, "/ws/notifications")
                .addInterceptors(tickets)
                .setHandshakeHandler(handshake)
                .setAllowedOriginPatterns(allowedOrigins);
    }
}
