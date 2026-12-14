package edu.weatherstation.application.facade;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import edu.weatherstation.application.query.WeatherQuery;
import edu.weatherstation.history.application.MeasurementHistoryService;
import edu.weatherstation.history.application.MeasurementPage;
import edu.weatherstation.history.application.MeasurementView;
import edu.weatherstation.history.application.SourceFreshness;
import edu.weatherstation.measurement.application.IngestionResult;
import edu.weatherstation.measurement.application.ObservationIngestionService;
import edu.weatherstation.shared.domain.WeatherObservation;

@Service
public class DefaultWeatherStationFacade implements WeatherStationFacade {
    private final MeasurementHistoryService history;
    private final ObservationIngestionService ingestion;
    private final NamedParameterJdbcTemplate jdbc;

    public DefaultWeatherStationFacade(MeasurementHistoryService history, ObservationIngestionService ingestion,
            NamedParameterJdbcTemplate jdbc) {
        this.history = history;
        this.ingestion = ingestion;
        this.jdbc = jdbc;
    }

    @Override public MeasurementPage searchMeasurements(WeatherQuery query) { return history.search(query); }
    @Override public List<MeasurementView> latestMeasurements(String sourceCode) { return history.latestByParameter(sourceCode); }
    @Override public MeasurementView getMeasurement(UUID id) { return history.get(id); }
    @Override public SourceFreshness sourceStatus(String sourceCode) { return history.sourceFreshness(sourceCode); }

    @Override public List<SourceFreshness> currentStatus() {
        return jdbc.query("SELECT code FROM weather_source ORDER BY code", (rs, row) -> rs.getString(1))
                .stream().map(history::sourceFreshness).toList();
    }

    @Override public List<SourceView> listSources() {
        return jdbc.query("""
                SELECT code, name, source_type, provider, attribution, enabled
                FROM weather_source ORDER BY name, code
                """, (rs, row) -> new SourceView(rs.getString("code"), rs.getString("name"),
                rs.getString("source_type"), rs.getString("provider"), rs.getString("attribution"), rs.getBoolean("enabled")));
    }

    @Override public List<ParameterView> listParameters() {
        return jdbc.query("""
                SELECT code, name, canonical_unit, description, enabled
                FROM parameter ORDER BY name, code
                """, (rs, row) -> new ParameterView(rs.getString("code"), rs.getString("name"),
                rs.getString("canonical_unit"), rs.getString("description"), rs.getBoolean("enabled")));
    }

    @Override public IngestionResult ingest(WeatherObservation observation) { return ingestion.ingest(observation); }
}
