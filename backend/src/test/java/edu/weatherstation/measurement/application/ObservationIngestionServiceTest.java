package edu.weatherstation.measurement.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import edu.weatherstation.shared.domain.DataQuality;
import edu.weatherstation.shared.domain.WeatherObservation;

class ObservationIngestionServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ObservationIngestionService ingestion = new ObservationIngestionService(jdbc);

    @Test
    void requiresAStableSourceObservationIdBeforeDatabaseAccess() {
        assertThatThrownBy(() -> ingestion.ingest(new WeatherObservation("simulator", " ",
                "AIR_TEMPERATURE", BigDecimal.TEN, "°C", Instant.now(), null, null,
                DataQuality.VALID, "SIMULATED", "test")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Identifiant d’observation source");
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsHalfSpecifiedCoordinatesBeforeDatabaseAccess() {
        assertThatThrownBy(() -> ingestion.ingest(new WeatherObservation("simulator", "qa-unit-1",
                "AIR_TEMPERATURE", BigDecimal.TEN, "°C", Instant.now(), 40.4, null,
                DataQuality.VALID, "SIMULATED", "test")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fournies ensemble");
        verifyNoInteractions(jdbc);
    }
}
