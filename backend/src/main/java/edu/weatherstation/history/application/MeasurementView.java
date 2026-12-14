package edu.weatherstation.history.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MeasurementView(
        UUID id,
        String sourceCode,
        String parameterCode,
        BigDecimal value,
        String unit,
        Instant observedAt,
        String dataKind,
        String quality,
        String provider,
        Double latitude,
        Double longitude) {
}
