package edu.weatherstation.measurement.application.port.out;

import edu.weatherstation.shared.domain.WeatherObservation;

import java.time.Instant;
import java.util.List;

/** Persistence port; adapters belong to measurement.infrastructure and must not leak into callers. */
public interface MeasurementRepository {

    WeatherObservation save(WeatherObservation observation);

    List<WeatherObservation> findBySourceAndPeriod(String sourceId, Instant from, Instant to);

    boolean existsBySourceObservationId(String sourceId, String sourceObservationId);
}
