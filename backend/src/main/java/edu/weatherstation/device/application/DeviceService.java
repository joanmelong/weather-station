package edu.weatherstation.device.application;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import edu.weatherstation.device.application.port.out.ActivationTokenHasher;
import edu.weatherstation.device.application.port.out.DeviceRepository;

@Service
public class DeviceService {
    private final DeviceRepository devices;
    private final ActivationTokenHasher tokenHasher;
    private final SecureRandom random = new SecureRandom();

    public DeviceService(DeviceRepository devices, ActivationTokenHasher tokenHasher) {
        this.devices = devices;
        this.tokenHasher = tokenHasher;
    }

    @Transactional
    public DeviceRegistration register(String username, String name) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("Authenticated owner is required");
        if (name == null || name.isBlank() || name.length() > 160) throw new IllegalArgumentException("Device name must be 1-160 characters");
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String externalId = UUID.randomUUID().toString();
        DeviceView device = devices.register(username, name.strip(), externalId, tokenHasher.hash(token));
        return new DeviceRegistration(device, token);
    }

    @Transactional(readOnly = true)
    public List<DeviceView> list(String username, boolean includeAllOwners) { return devices.list(username, includeAllOwners); }

    @Transactional(readOnly = true)
    public DeviceView get(UUID id, String username, boolean includeAllOwners) { return devices.get(id, username, includeAllOwners); }

    @Transactional
    public DeviceView activate(String externalId, String activationToken) {
        if (externalId == null || activationToken == null || activationToken.length() < 32 || activationToken.length() > 128)
            throw new IllegalArgumentException("A valid externalId and activationToken are required");
        if (!devices.activate(externalId, tokenHasher.hash(activationToken)))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Activation token is invalid or already used");
        return devices.getByExternalId(externalId);
    }

    @Transactional
    public DeviceView revoke(UUID id, String username, boolean includeAllOwners) {
        devices.revoke(id, username, includeAllOwners);
        return devices.get(id, username, includeAllOwners);
    }

    @Transactional
    public DeviceView enableGlobalSubscription(UUID id, String username, boolean includeAllOwners) {
        devices.get(id, username, includeAllOwners);
        devices.enableGlobalSubscription(id);
        return devices.get(id, username, includeAllOwners);
    }

    @Transactional
    public DeviceView disableGlobalSubscription(UUID id, String username, boolean includeAllOwners) {
        devices.get(id, username, includeAllOwners);
        devices.disableGlobalSubscription(id);
        return devices.get(id, username, includeAllOwners);
    }
}
