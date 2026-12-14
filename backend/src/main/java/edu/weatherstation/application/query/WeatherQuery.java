package edu.weatherstation.application.query;

import java.time.Instant;

/** Transport-neutral query shared by REST and SOAP adapters through the application facade. */
public record WeatherQuery(
        String sourceId,
        String parameterCode,
        Instant from,
        Instant to,
        int page,
        int size) {
}
