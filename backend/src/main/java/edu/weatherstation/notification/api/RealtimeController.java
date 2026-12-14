package edu.weatherstation.notification.api;

import java.util.List;
import java.util.UUID;

import edu.weatherstation.notification.application.RealtimeReplayService;
import edu.weatherstation.notification.application.ReplayPage;
import edu.weatherstation.notification.application.WebSocketTicketService;
import edu.weatherstation.notification.application.OutboxStatus;
import edu.weatherstation.notification.application.port.out.OutboxStore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/realtime")
public class RealtimeController {
    private final WebSocketTicketService tickets;
    private final RealtimeReplayService replay;
    private final OutboxStore outbox;

    public RealtimeController(WebSocketTicketService tickets, RealtimeReplayService replay, OutboxStore outbox) {
        this.tickets = tickets;
        this.replay = replay;
        this.outbox = outbox;
    }

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public WebSocketConnectionTicket issueTicket(@Valid @RequestBody TicketRequest request, Authentication authentication) {
        var ticket = tickets.issue(request.deviceId(), authentication.getName(), canManageAll(authentication));
        return new WebSocketConnectionTicket(ticket.token(), "/ws/notifications",
                List.of("weather-station.v1", "ticket." + ticket.token()), ticket.expiresAt());
    }

    @GetMapping("/events")
    public ReplayPage replay(@RequestParam UUID deviceId, @RequestParam UUID after,
            @RequestParam(defaultValue = "100") int limit, Authentication authentication) {
        return replay.replay(deviceId, authentication.getName(), canManageAll(authentication), after, limit);
    }

    @GetMapping("/outbox-status")
    public OutboxStatus outboxStatus() { return outbox.status(); }

    private static boolean canManageAll(Authentication authentication) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_OPERATOR"));
    }

    public record TicketRequest(@NotNull UUID deviceId) {}
    public record WebSocketConnectionTicket(String token, String path, List<String> subprotocols,
                                           java.time.Instant expiresAt) {}
}
