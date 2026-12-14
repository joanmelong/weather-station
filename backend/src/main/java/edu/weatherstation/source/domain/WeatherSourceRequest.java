package edu.weatherstation.source.domain;

import java.time.Instant;
import java.util.Set;

/** Provider-neutral query used when requesting weather observations. */
public record WeatherSourceRequest(
        double latitude,
        double longitude,
        Instant from,
        Instant to,
        Set<String> parameterCodes) {
}
