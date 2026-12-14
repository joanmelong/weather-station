package edu.weatherstation.notification.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.history.application.MeasurementView;
import edu.weatherstation.notification.application.MeasurementNotification;
import edu.weatherstation.notification.application.OutboxRecord;
import edu.weatherstation.notification.application.OutboxStatus;
import edu.weatherstation.notification.application.port.out.OutboxStore;

@Repository
public class JdbcOutboxRepository implements OutboxStore {
    private static final RowMapper<MeasurementNotification> NOTIFICATION_MAPPER = (rs, row) -> new MeasurementNotification(
            rs.getObject("event_id", UUID.class), rs.getTimestamp("event_occurred_at").toInstant(),
            new MeasurementView(rs.getObject("measurement_id", UUID.class), rs.getString("source_code"),
                    rs.getString("parameter_code"), rs.getBigDecimal("value"), rs.getString("canonical_unit"),
                    rs.getTimestamp("observed_at").toInstant(), rs.getString("data_kind"), rs.getString("quality"),
                    rs.getString("provider"), rs.getObject("latitude", Double.class), rs.getObject("longitude", Double.class)));

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public JdbcOutboxRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @Override @Transactional
    public List<OutboxRecord> claimBatch(int maxAttempts, int batchSize) {
        jdbc.update("""
                UPDATE outbox_event SET failed_at=now(),claimed_until=NULL,
                    last_error=COALESCE(last_error,'Delivery lease expired after the final attempt')
                WHERE published_at IS NULL AND failed_at IS NULL AND attempts>=?
                  AND claimed_until IS NOT NULL AND claimed_until<now()
                """, maxAttempts);
        var claimed = jdbc.query("""
                WITH picked AS (
                    SELECT id FROM outbox_event
                    WHERE published_at IS NULL AND failed_at IS NULL AND attempts < ?
                      AND (claimed_until IS NULL OR claimed_until < now())
                    ORDER BY occurred_at,id
                    LIMIT ? FOR UPDATE SKIP LOCKED
                )
                UPDATE outbox_event e SET attempts=e.attempts+1,claimed_until=now()+interval '30 seconds'
                FROM picked p WHERE e.id=p.id
                RETURNING e.id,e.event_type,e.aggregate_id,e.occurred_at,e.attempts
                """, (rs, row) -> new OutboxRecord(rs.getObject("id", UUID.class), rs.getString("event_type"),
                rs.getObject("aggregate_id", UUID.class), rs.getTimestamp("occurred_at").toInstant(), rs.getInt("attempts")),
                maxAttempts, batchSize);
        return claimed.stream().sorted(java.util.Comparator.comparing(OutboxRecord::occurredAt)
                .thenComparing(OutboxRecord::id)).toList();
    }

    @Override public MeasurementNotification loadNotification(OutboxRecord event) {
        var rows = jdbc.query("""
                SELECT e.id AS event_id,e.occurred_at AS event_occurred_at,m.id AS measurement_id,
                       s.code AS source_code,p.code AS parameter_code,m.value,m.canonical_unit,m.observed_at,
                       m.data_kind,m.quality,m.provenance ->> 'provider' AS provider,
                       ST_Y(m.location) AS latitude,ST_X(m.location) AS longitude
                FROM outbox_event e JOIN measurement m ON m.id=e.aggregate_id
                JOIN weather_source s ON s.id=m.source_id JOIN parameter p ON p.id=m.parameter_id
                WHERE e.id=? AND e.event_type='MeasurementCreated'
                """, NOTIFICATION_MAPPER, event.id());
        if (rows.isEmpty()) throw new IllegalStateException("Outbox event has no persisted measurement");
        return rows.getFirst();
    }

    @Override @Transactional
    public void markPublished(UUID id) {
        jdbc.update("UPDATE outbox_event SET published_at=now(),claimed_until=NULL,last_error=NULL WHERE id=? AND published_at IS NULL", id);
    }

    @Override @Transactional
    public void markFailed(UUID id, int maxAttempts, String error) {
        String boundedError = error == null ? "Unknown delivery error" : error.substring(0, Math.min(1000, error.length()));
        jdbc.update("""
                UPDATE outbox_event SET claimed_until=NULL,last_error=?,
                    failed_at=CASE WHEN attempts>=? THEN now() ELSE failed_at END
                WHERE id=? AND published_at IS NULL
                """, boundedError, maxAttempts, id);
    }

    @Override public List<MeasurementNotification> findAfter(UUID cursor, int limit) {
        if (cursor == null) return List.of();
        var cursorRows = jdbc.query("SELECT occurred_at,event_type FROM outbox_event WHERE id=?",
                (rs, row) -> new Cursor(rs.getTimestamp(1).toInstant(), rs.getString(2)), cursor);
        if (cursorRows.isEmpty() || !"MeasurementCreated".equals(cursorRows.getFirst().eventType()))
            throw new NoSuchElementException("Unknown measurement event cursor");
        var parameters = new MapSqlParameterSource().addValue("cursorAt", Timestamp.from(cursorRows.getFirst().occurredAt()))
                .addValue("cursorId", cursor).addValue("limit", limit);
        return namedJdbc.query("""
                SELECT e.id AS event_id,e.occurred_at AS event_occurred_at,m.id AS measurement_id,
                       s.code AS source_code,p.code AS parameter_code,m.value,m.canonical_unit,m.observed_at,
                       m.data_kind,m.quality,m.provenance ->> 'provider' AS provider,
                       ST_Y(m.location) AS latitude,ST_X(m.location) AS longitude
                FROM outbox_event e JOIN measurement m ON m.id=e.aggregate_id
                JOIN weather_source s ON s.id=m.source_id JOIN parameter p ON p.id=m.parameter_id
                WHERE e.event_type='MeasurementCreated' AND (e.occurred_at,e.id) > (:cursorAt,:cursorId)
                ORDER BY e.occurred_at,e.id LIMIT :limit
                """, parameters, NOTIFICATION_MAPPER);
    }

    @Override public OutboxStatus status() {
        return jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE published_at IS NULL AND failed_at IS NULL) AS pending,
                       count(*) FILTER (WHERE failed_at IS NOT NULL) AS failed,
                       min(occurred_at) FILTER (WHERE published_at IS NULL AND failed_at IS NULL) AS oldest_pending
                FROM outbox_event
                """, (rs, row) -> new OutboxStatus(rs.getLong("pending"), rs.getLong("failed"),
                rs.getTimestamp("oldest_pending") == null ? null : rs.getTimestamp("oldest_pending").toInstant()));
    }

    private record Cursor(Instant occurredAt, String eventType) {}
}
