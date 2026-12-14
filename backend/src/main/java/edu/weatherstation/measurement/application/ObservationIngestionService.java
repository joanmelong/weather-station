package edu.weatherstation.measurement.application;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.shared.domain.WeatherObservation;

@Service
public class ObservationIngestionService {
    private final JdbcTemplate jdbc;
    public ObservationIngestionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public IngestionResult ingest(WeatherObservation observation) {
        if (observation == null || observation.sourceId() == null || observation.parameterCode() == null
                || observation.value() == null || observation.unit() == null || observation.observedAt() == null)
            throw new IllegalArgumentException("Source, paramètre, valeur, unité et horodatage sont obligatoires");
        if (observation.sourceObservationId() == null || observation.sourceObservationId().isBlank())
            throw new IllegalArgumentException("Identifiant d’observation source obligatoire pour l’idempotence");
        if ((observation.latitude() == null) != (observation.longitude() == null)) throw new IllegalArgumentException("Latitude et longitude doivent être fournies ensemble");
        if (observation.latitude() != null && (observation.latitude() < -90 || observation.latitude() > 90 || observation.longitude() < -180 || observation.longitude() > 180))
            throw new IllegalArgumentException("Coordonnées hors limites WGS84");
        if (observation.observedAt().isAfter(java.time.Instant.now().plusSeconds(86_400))) throw new IllegalArgumentException("Horodatage futur incohérent");

        var ids = jdbc.query("""
                SELECT s.id, p.id, p.canonical_unit FROM weather_source s
                JOIN source_parameter sp ON sp.source_id=s.id
                JOIN parameter p ON p.id=sp.parameter_id
                WHERE s.code=? AND s.enabled AND p.code=? AND p.enabled AND sp.accepted_unit=?
                """, rs -> rs.next() ? new UUID[]{rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)} : null,
                observation.sourceId(), observation.parameterCode(), observation.unit());
        if (ids == null) {
            Boolean sourceExists = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM weather_source WHERE code=?)", Boolean.class, observation.sourceId());
            if (Boolean.TRUE.equals(sourceExists)) throw new IllegalArgumentException("Source désactivée, paramètre inconnu/inactif ou unité non autorisée");
            throw new IllegalArgumentException("Source inconnue: " + observation.sourceId());
        }
        String canonicalUnit = jdbc.queryForObject("SELECT canonical_unit FROM parameter WHERE id=?", String.class, ids[1]);
        BigDecimal normalized = normalize(observation.parameterCode(), observation.value(), observation.unit(), canonicalUnit);
        validateRange(observation.parameterCode(), normalized);
        var inserted = jdbc.query("""
                INSERT INTO measurement(source_id, parameter_id, source_observation_id, data_kind, value, canonical_unit,
                    observed_at, location, quality, provenance)
                VALUES (?, ?, ?, ?, ?, ?, ?,
                    CASE WHEN CAST(? AS double precision) IS NULL THEN NULL
                         ELSE ST_SetSRID(ST_MakePoint(CAST(? AS double precision), CAST(? AS double precision)),4326) END,
                    ?, jsonb_build_object('provider', ?, 'originalUnit', ?))
                ON CONFLICT (source_id, source_observation_id) WHERE source_observation_id IS NOT NULL DO NOTHING
                RETURNING id
                """, rs -> rs.next() ? rs.getObject(1, UUID.class) : null,
                ids[0], ids[1], observation.sourceObservationId(), observation.dataKind(), normalized, canonicalUnit,
                Timestamp.from(observation.observedAt()), observation.longitude(), observation.longitude(), observation.latitude(),
                observation.quality().name(), observation.provider(), observation.unit());
        if (inserted == null) {
            UUID existing = jdbc.queryForObject("SELECT id FROM measurement WHERE source_id=? AND source_observation_id=?", UUID.class, ids[0], observation.sourceObservationId());
            return new IngestionResult(existing, true);
        }
        jdbc.update("""
                INSERT INTO outbox_event(aggregate_type, aggregate_id, event_type, payload)
                VALUES ('Measurement', ?, 'MeasurementCreated', jsonb_build_object('measurementId', ?, 'sourceId', ?, 'parameterCode', ?))
                """, inserted, inserted, observation.sourceId(), observation.parameterCode());
        return new IngestionResult(inserted, false);
    }

    private static BigDecimal normalize(String code, BigDecimal value, String unit, String canonical) {
        if (unit.equals(canonical)) return value;
        return switch (code + ":" + unit + ":" + canonical) {
            case "AIR_TEMPERATURE:°F:°C" -> value.subtract(BigDecimal.valueOf(32)).multiply(BigDecimal.valueOf(5)).divide(BigDecimal.valueOf(9), 8, java.math.RoundingMode.HALF_UP);
            case "AIR_PRESSURE:Pa:hPa" -> value.divide(BigDecimal.valueOf(100), 8, java.math.RoundingMode.HALF_UP);
            default -> throw new IllegalArgumentException("Conversion d’unité non supportée: " + unit + " → " + canonical);
        };
    }
    private static void validateRange(String code, BigDecimal value) {
        boolean valid = switch (code) {
            case "AIR_TEMPERATURE" -> value.compareTo(BigDecimal.valueOf(-100)) >= 0 && value.compareTo(BigDecimal.valueOf(70)) <= 0;
            case "RELATIVE_HUMIDITY" -> value.compareTo(BigDecimal.ZERO) >= 0 && value.compareTo(BigDecimal.valueOf(100)) <= 0;
            case "AIR_PRESSURE" -> value.compareTo(BigDecimal.valueOf(800)) >= 0 && value.compareTo(BigDecimal.valueOf(1100)) <= 0;
            default -> true;
        };
        if (!valid) throw new IllegalArgumentException("Valeur hors plage plausible pour " + code);
    }
}
