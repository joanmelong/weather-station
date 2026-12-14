package edu.weatherstation.device.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.device.application.DeviceView;
import edu.weatherstation.device.application.port.out.DeviceRepository;

@Repository
public class JdbcDeviceRepository implements DeviceRepository {
    private static final String VIEW_COLUMNS = "d.id,d.external_id,d.name,d.status,d.created_at,d.activated_at,d.revoked_at," +
            "EXISTS(SELECT 1 FROM subscription sub WHERE sub.device_id=d.id AND sub.parameter_id IS NULL) AS global_subscription";
    private final JdbcTemplate jdbc;

    public JdbcDeviceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override @Transactional
    public DeviceView register(String username, String name, String externalId, String activationTokenHash) {
        var ids = jdbc.query("""
                INSERT INTO device(owner_id,external_id,name,status,activation_token_hash)
                SELECT id,?,?, 'PENDING', ? FROM app_user WHERE username=? AND enabled
                RETURNING id
                """, (rs, row) -> rs.getObject(1, UUID.class), externalId, name, activationTokenHash, username);
        if (ids.isEmpty()) throw new NoSuchElementException("Owner account not found");
        UUID id = ids.getFirst();
        enableGlobalSubscription(id);
        return get(id, username, false);
    }

    @Override
    public List<DeviceView> list(String username, boolean includeAllOwners) {
        return jdbc.query("SELECT " + VIEW_COLUMNS + " FROM device d JOIN app_user u ON u.id=d.owner_id "
                + "WHERE (? OR u.username=?) ORDER BY d.created_at DESC,d.id", this::map, includeAllOwners, username);
    }

    @Override
    public DeviceView get(UUID id, String username, boolean includeAllOwners) {
        var result = jdbc.query("SELECT " + VIEW_COLUMNS + " FROM device d JOIN app_user u ON u.id=d.owner_id "
                + "WHERE d.id=? AND (? OR u.username=?)", this::map, id, includeAllOwners, username);
        if (result.isEmpty()) throw new NoSuchElementException("Device not found");
        return result.getFirst();
    }

    @Override
    public DeviceView getByExternalId(String externalId) {
        var result = jdbc.query("SELECT " + VIEW_COLUMNS + " FROM device d WHERE d.external_id=?", this::map, externalId);
        if (result.isEmpty()) throw new NoSuchElementException("Device not found");
        return result.getFirst();
    }

    @Override @Transactional
    public boolean activate(String externalId, String activationTokenHash) {
        return jdbc.update("""
                UPDATE device SET status='ACTIVE',activated_at=now(),activation_token_hash=NULL
                WHERE external_id=? AND status='PENDING' AND activation_token_hash=?
                """, externalId, activationTokenHash) == 1;
    }

    @Override @Transactional
    public void revoke(UUID id, String username, boolean includeAllOwners) {
        int updated = jdbc.update("""
                UPDATE device d SET status='REVOKED',revoked_at=COALESCE(revoked_at,now()),activation_token_hash=NULL
                FROM app_user u WHERE d.owner_id=u.id AND d.id=? AND (? OR u.username=?)
                """, id, includeAllOwners, username);
        if (updated == 0) throw new NoSuchElementException("Device not found");
    }

    @Override @Transactional
    public void enableGlobalSubscription(UUID id) {
        jdbc.update("""
                INSERT INTO subscription(device_id,parameter_id)
                SELECT id,NULL FROM device WHERE id=? AND status<>'REVOKED'
                ON CONFLICT (device_id) WHERE parameter_id IS NULL DO NOTHING
                """, id);
    }

    @Override @Transactional
    public void disableGlobalSubscription(UUID id) {
        jdbc.update("DELETE FROM subscription WHERE device_id=? AND parameter_id IS NULL", id);
    }

    @Override
    public List<UUID> activeSubscribers(String parameterCode) {
        return jdbc.query("""
                SELECT DISTINCT d.id FROM device d JOIN subscription sub ON sub.device_id=d.id
                LEFT JOIN parameter p ON p.id=sub.parameter_id
                WHERE d.status='ACTIVE' AND (sub.parameter_id IS NULL OR p.code=?)
                ORDER BY d.id
                """, (rs, row) -> rs.getObject(1, UUID.class), parameterCode);
    }

    private DeviceView map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new DeviceView(rs.getObject("id", UUID.class), rs.getString("external_id"), rs.getString("name"),
                rs.getString("status"), instant(rs.getTimestamp("created_at")), instant(rs.getTimestamp("activated_at")),
                instant(rs.getTimestamp("revoked_at")), rs.getBoolean("global_subscription"));
    }

    private static Instant instant(Timestamp timestamp) { return timestamp == null ? null : timestamp.toInstant(); }
}
