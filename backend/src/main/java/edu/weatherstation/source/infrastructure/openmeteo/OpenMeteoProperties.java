package edu.weatherstation.source.infrastructure.openmeteo;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("weather.open-meteo")
public record OpenMeteoProperties(String baseUrl) {
    public OpenMeteoProperties { if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://api.open-meteo.com/v1"; }
}
