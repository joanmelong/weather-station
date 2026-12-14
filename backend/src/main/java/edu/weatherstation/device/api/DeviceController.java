package edu.weatherstation.device.api;

import java.util.List;
import java.util.UUID;

import edu.weatherstation.device.application.DeviceRegistration;
import edu.weatherstation.device.application.DeviceService;
import edu.weatherstation.device.application.DeviceView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/devices")
public class DeviceController {
    private final DeviceService devices;
    public DeviceController(DeviceService devices) { this.devices = devices; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DeviceRegistration register(@Valid @RequestBody RegisterDevice request, Authentication authentication) {
        return devices.register(authentication.getName(), request.name());
    }

    @GetMapping
    public List<DeviceView> list(Authentication authentication) {
        return devices.list(authentication.getName(), canManageAll(authentication));
    }

    @GetMapping("/{id}")
    public DeviceView get(@PathVariable UUID id, Authentication authentication) {
        return devices.get(id, authentication.getName(), canManageAll(authentication));
    }

    @PostMapping("/activate")
    public DeviceView activate(@Valid @RequestBody ActivateDevice request) {
        return devices.activate(request.externalId(), request.activationToken());
    }

    @PostMapping("/{id}/revoke")
    public DeviceView revoke(@PathVariable UUID id, Authentication authentication) {
        return devices.revoke(id, authentication.getName(), canManageAll(authentication));
    }

    @PutMapping("/{id}/subscriptions/global")
    public DeviceView subscribeGlobally(@PathVariable UUID id, Authentication authentication) {
        return devices.enableGlobalSubscription(id, authentication.getName(), canManageAll(authentication));
    }

    @DeleteMapping("/{id}/subscriptions/global")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribeGlobally(@PathVariable UUID id, Authentication authentication) {
        devices.disableGlobalSubscription(id, authentication.getName(), canManageAll(authentication));
    }

    private static boolean canManageAll(Authentication authentication) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_OPERATOR"));
    }

    public record RegisterDevice(@NotBlank @Size(max = 160) String name) {}
    public record ActivateDevice(@NotBlank @Size(max = 80) String externalId,
            @NotBlank @Size(min = 32, max = 128) String activationToken) {}
}
