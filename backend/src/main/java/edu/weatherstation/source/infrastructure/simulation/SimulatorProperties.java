package edu.weatherstation.source.infrastructure.simulation;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("weather.simulator")
public record SimulatorProperties(boolean enabled, long intervalMs, double temperatureMin,
        double temperatureMax, double humidityMin, double humidityMax, double pressureMin,
        double pressureMax, double latitude, double longitude) {
    public SimulatorProperties {
        if (intervalMs <= 0) intervalMs = 3_600_000;
        if (temperatureMax <= temperatureMin) { temperatureMin = 10; temperatureMax = 35; }
        if (humidityMax <= humidityMin) { humidityMin = 20; humidityMax = 95; }
        if (pressureMax <= pressureMin) { pressureMin = 980; pressureMax = 1035; }
    }
}
