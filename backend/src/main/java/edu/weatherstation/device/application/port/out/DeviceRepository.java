package edu.weatherstation.device.application.port.out;

import java.util.List;
import java.util.UUID;

import edu.weatherstation.device.application.DeviceView;

public interface DeviceRepository {
    DeviceView register(String username, String name, String externalId, String activationTokenHash);
    List<DeviceView> list(String username, boolean includeAllOwners);
    DeviceView get(UUID id, String username, boolean includeAllOwners);
    DeviceView getByExternalId(String externalId);
    boolean activate(String externalId, String activationTokenHash);
    void revoke(UUID id, String username, boolean includeAllOwners);
    void enableGlobalSubscription(UUID id);
    void disableGlobalSubscription(UUID id);
    List<UUID> activeSubscribers(String parameterCode);
}
