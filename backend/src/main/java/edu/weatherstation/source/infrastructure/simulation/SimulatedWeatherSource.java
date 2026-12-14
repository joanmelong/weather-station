package edu.weatherstation.source.infrastructure.simulation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import edu.weatherstation.shared.domain.DataQuality;
import edu.weatherstation.shared.domain.WeatherObservation;
import edu.weatherstation.source.domain.WeatherSource;
import edu.weatherstation.source.domain.WeatherSourceRequest;

@Component("simulated")
@ConditionalOnProperty(prefix = "weather.simulator", name = "enabled", havingValue = "true")
public class SimulatedWeatherSource implements WeatherSource {
    private final SimulatorProperties properties;
    public SimulatedWeatherSource(SimulatorProperties properties) { this.properties = properties; }

    @Override public List<WeatherObservation> fetchObservations(WeatherSourceRequest request) {
        var result = new ArrayList<WeatherObservation>();
        var parameters = request.parameterCodes() == null || request.parameterCodes().isEmpty()
                ? List.of("AIR_TEMPERATURE", "RELATIVE_HUMIDITY", "AIR_PRESSURE") : request.parameterCodes().stream().sorted().toList();
        for (Instant at = request.from().truncatedTo(ChronoUnit.HOURS); !at.isAfter(request.to()) && result.size() < 240; at = at.plus(1, ChronoUnit.HOURS)) {
            for (String code : parameters) {
                double value; String unit;
                switch (code) {
                    case "AIR_TEMPERATURE" -> { value = between(properties.temperatureMin(), properties.temperatureMax()); unit = "°C"; }
                    case "RELATIVE_HUMIDITY" -> { value = between(properties.humidityMin(), properties.humidityMax()); unit = "%"; }
                    case "AIR_PRESSURE" -> { value = between(properties.pressureMin(), properties.pressureMax()); unit = "hPa"; }
                    default -> throw new IllegalArgumentException("Unsupported simulated parameter: " + code);
                }
                result.add(new WeatherObservation("simulator", "simulator:" + at + ":" + code, code,
                        BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP), unit, at,
                        request.latitude(), request.longitude(), DataQuality.SUSPECT, "SIMULATED", "Weather Station simulator"));
            }
        }
        return List.copyOf(result);
    }

    private static double between(double min, double max) { return ThreadLocalRandom.current().nextDouble(min, max); }
}
