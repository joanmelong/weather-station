package edu.weatherstation.shared.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** Provider-independent observation shared by acquisition and measurement contracts. */
public record WeatherObservation(
        String sourceId,
        String sourceObservationId,
        String parameterCode,
        BigDecimal value,
        String unit,
        Instant observedAt,
        Double latitude,
        Double longitude,
        DataQuality quality,
        String dataKind,
        String provider) {
}
