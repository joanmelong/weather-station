package edu.weatherstation.shared.api;

import java.math.BigDecimal;
import java.time.Instant;

import edu.weatherstation.shared.domain.DataQuality;
import edu.weatherstation.shared.domain.WeatherObservation;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ObservationRequest(
        @NotBlank @Size(max = 80) String sourceId,
        @NotBlank @Size(max = 255) String sourceObservationId,
        @NotBlank @Size(max = 80) String parameterCode,
        @NotNull BigDecimal value,
        @NotBlank @Size(max = 32) String unit,
        @NotNull Instant observedAt,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @NotNull DataQuality quality,
        @NotBlank @Pattern(regexp = "OBSERVATION|FORECAST|SIMULATED") String dataKind,
        @Size(max = 160) String provider) {
    public WeatherObservation toDomain() {
        return new WeatherObservation(sourceId, sourceObservationId, parameterCode, value, unit, observedAt,
                latitude, longitude, quality, dataKind, provider);
    }
}
