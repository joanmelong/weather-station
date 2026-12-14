package edu.weatherstation.history.application;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.application.query.WeatherQuery;

@Service
@Transactional(readOnly = true)
public class MeasurementHistoryService {
    private static final int MAX_PAGE_SIZE = 200;
    private static final RowMapper<MeasurementView> MEASUREMENT_MAPPER = (rs, row) -> new MeasurementView(
            rs.getObject("id", UUID.class), rs.getString("source_code"), rs.getString("parameter_code"),
            rs.getBigDecimal("value"), rs.getString("canonical_unit"), rs.getTimestamp("observed_at").toInstant(),
            rs.getString("data_kind"), rs.getString("quality"), rs.getString("provider"),
            rs.getObject("latitude", Double.class), rs.getObject("longitude", Double.class));

    private final NamedParameterJdbcTemplate jdbc;
    private final long staleAfterSeconds;

    public MeasurementHistoryService(NamedParameterJdbcTemplate jdbc,
            @Value("${weather.history.stale-after-seconds:7200}") long staleAfterSeconds) {
        this.jdbc = jdbc;
        this.staleAfterSeconds = Math.max(60, staleAfterSeconds);
    }

    public MeasurementPage search(WeatherQuery query) {
        validate(query);
        var params = parameters(query);
        String where = whereClause(query);
        long total = jdbc.queryForObject("SELECT count(*) FROM measurement m JOIN weather_source s ON s.id=m.source_id "
                + "JOIN parameter p ON p.id=m.parameter_id " + where, params, Long.class);
        int offset = Math.multiplyExact(query.page(), query.size());
        String sortColumn = "value".equals(query.sortBy()) ? "m.value" : "m.observed_at";
        String direction = "asc".equalsIgnoreCase(query.direction()) ? "ASC" : "DESC";
        var rows = jdbc.query("""
                SELECT m.id, s.code AS source_code, p.code AS parameter_code, m.value, m.canonical_unit,
                       m.observed_at, m.data_kind, m.quality, m.provenance ->> 'provider' AS provider,
                       ST_Y(m.location) AS latitude, ST_X(m.location) AS longitude
                FROM measurement m
                JOIN weather_source s ON s.id=m.source_id
                JOIN parameter p ON p.id=m.parameter_id
                """ + where + " ORDER BY " + sortColumn + " " + direction + ", m.id " + direction
                + " LIMIT :limit OFFSET :offset", params.addValue("limit", query.size()).addValue("offset", offset),
                MEASUREMENT_MAPPER);
        int totalPages = (int) Math.ceil((double) total / query.size());
        return new MeasurementPage(rows, total, query.page(), query.size(), totalPages);
    }

    public List<MeasurementView> latestByParameter(String sourceCode) {
        var params = new MapSqlParameterSource("sourceCode", sourceCode);
        return jdbc.query("""
                SELECT DISTINCT ON (p.code) m.id, s.code AS source_code, p.code AS parameter_code, m.value,
                       m.canonical_unit, m.observed_at, m.data_kind, m.quality,
                       m.provenance ->> 'provider' AS provider, ST_Y(m.location) AS latitude,
                       ST_X(m.location) AS longitude
                FROM measurement m JOIN weather_source s ON s.id=m.source_id
                JOIN parameter p ON p.id=m.parameter_id
                WHERE (CAST(:sourceCode AS varchar) IS NULL OR s.code=:sourceCode)
                ORDER BY p.code, m.observed_at DESC, m.id DESC
                """, params, MEASUREMENT_MAPPER);
    }

    public MeasurementView get(UUID id) {
        var results = jdbc.query("""
                SELECT m.id, s.code AS source_code, p.code AS parameter_code, m.value, m.canonical_unit,
                       m.observed_at, m.data_kind, m.quality, m.provenance ->> 'provider' AS provider,
                       ST_Y(m.location) AS latitude, ST_X(m.location) AS longitude
                FROM measurement m JOIN weather_source s ON s.id=m.source_id
                JOIN parameter p ON p.id=m.parameter_id WHERE m.id=:id
                """, new MapSqlParameterSource("id", id), MEASUREMENT_MAPPER);
        if (results.isEmpty()) throw new NoSuchElementException("Measurement not found: " + id);
        return results.getFirst();
    }

    public SourceFreshness sourceFreshness(String sourceCode) {
        var results = jdbc.query("""
                SELECT s.code, s.enabled, max(m.observed_at) AS latest_at
                FROM weather_source s LEFT JOIN measurement m ON m.source_id=s.id
                WHERE s.code=:sourceCode GROUP BY s.id, s.code, s.enabled
                """, new MapSqlParameterSource("sourceCode", sourceCode), (rs, row) -> {
                    var timestamp = rs.getTimestamp("latest_at");
                    Instant latest = timestamp == null ? null : timestamp.toInstant();
                    String state = latest == null ? "NO_DATA" : latest.isBefore(Instant.now().minusSeconds(staleAfterSeconds)) ? "STALE" : "FRESH";
                    return new SourceFreshness(rs.getString("code"), rs.getBoolean("enabled"), state, latest, staleAfterSeconds);
                });
        if (results.isEmpty()) throw new NoSuchElementException("Unknown source: " + sourceCode);
        return results.getFirst();
    }

    private static MapSqlParameterSource parameters(WeatherQuery q) {
        return new MapSqlParameterSource().addValue("source", q.sourceId()).addValue("parameter", q.parameterCode())
                .addValue("kind", q.dataKind()).addValue("quality", q.quality())
                .addValue("from", q.from() == null ? null : Timestamp.from(q.from()))
                .addValue("to", q.to() == null ? null : Timestamp.from(q.to()))
                .addValue("minLat", q.minLatitude()).addValue("minLon", q.minLongitude())
                .addValue("maxLat", q.maxLatitude()).addValue("maxLon", q.maxLongitude());
    }

    private static String whereClause(WeatherQuery q) {
        return " WHERE (CAST(:source AS varchar) IS NULL OR s.code=:source) "
                + "AND (CAST(:parameter AS varchar) IS NULL OR p.code=:parameter) "
                + "AND (CAST(:kind AS varchar) IS NULL OR m.data_kind=:kind) "
                + "AND (CAST(:quality AS varchar) IS NULL OR m.quality=:quality) "
                + "AND (CAST(:from AS timestamptz) IS NULL OR m.observed_at>=:from) "
                + "AND (CAST(:to AS timestamptz) IS NULL OR m.observed_at<=:to) "
                + "AND (CAST(:minLat AS double precision) IS NULL OR (m.location IS NOT NULL AND ST_Y(m.location)>=:minLat)) "
                + "AND (CAST(:minLon AS double precision) IS NULL OR (m.location IS NOT NULL AND ST_X(m.location)>=:minLon)) "
                + "AND (CAST(:maxLat AS double precision) IS NULL OR (m.location IS NOT NULL AND ST_Y(m.location)<=:maxLat)) "
                + "AND (CAST(:maxLon AS double precision) IS NULL OR (m.location IS NOT NULL AND ST_X(m.location)<=:maxLon))";
    }

    private static void validate(WeatherQuery q) {
        if (q == null) throw new IllegalArgumentException("Search criteria are required");
        if (q.page() < 0 || q.size() < 1 || q.size() > MAX_PAGE_SIZE)
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and " + MAX_PAGE_SIZE);
        if (q.page() > Integer.MAX_VALUE / q.size()) throw new IllegalArgumentException("Requested page offset is too large");
        if (q.from() != null && q.to() != null && q.from().isAfter(q.to()))
            throw new IllegalArgumentException("from must be before or equal to to");
        if (q.dataKind() != null && !List.of("OBSERVATION", "FORECAST", "SIMULATED").contains(q.dataKind()))
            throw new IllegalArgumentException("Unknown dataKind");
        if (q.quality() != null && !List.of("VALID", "SUSPECT", "INVALID", "UNKNOWN").contains(q.quality()))
            throw new IllegalArgumentException("Unknown quality");
        if (q.sortBy() != null && !List.of("observedAt", "value").contains(q.sortBy()))
            throw new IllegalArgumentException("sortBy must be observedAt or value");
        if (q.direction() != null && !List.of("asc", "desc").contains(q.direction().toLowerCase()))
            throw new IllegalArgumentException("direction must be asc or desc");
        boolean anyBound = q.minLatitude() != null || q.minLongitude() != null || q.maxLatitude() != null || q.maxLongitude() != null;
        if (anyBound && (q.minLatitude() == null || q.minLongitude() == null || q.maxLatitude() == null || q.maxLongitude() == null))
            throw new IllegalArgumentException("All four spatial bounds are required together");
        if (anyBound && (q.minLatitude() < -90 || q.maxLatitude() > 90 || q.minLatitude() > q.maxLatitude()
                || q.minLongitude() < -180 || q.maxLongitude() > 180 || q.minLongitude() > q.maxLongitude()))
            throw new IllegalArgumentException("Invalid WGS84 bounding box");
    }
}
