package edu.weatherstation.application.query;

import java.time.Instant;

/** Transport-neutral query shared by REST and SOAP adapters through the application facade. */
public record WeatherQuery(
        String sourceId,
        String parameterCode,
        String dataKind,
        String quality,
        Instant from,
        Instant to,
        int page,
        int size,
        String sortBy,
        String direction,
        Double minLatitude,
        Double minLongitude,
        Double maxLatitude,
        Double maxLongitude) {
}
