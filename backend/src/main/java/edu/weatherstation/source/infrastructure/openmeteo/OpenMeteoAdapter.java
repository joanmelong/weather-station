package edu.weatherstation.source.infrastructure.openmeteo;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;
import edu.weatherstation.shared.domain.DataQuality;
import edu.weatherstation.shared.domain.WeatherObservation;
import edu.weatherstation.source.domain.WeatherSource;
import edu.weatherstation.source.domain.WeatherSourceRequest;

@Component
public class OpenMeteoAdapter implements WeatherSource {
    private final OpenMeteoClient client;
    public OpenMeteoAdapter(OpenMeteoClient client) { this.client = client; }

    @Override public List<WeatherObservation> fetchObservations(WeatherSourceRequest request) {
        var forecast = client.fetch(request.latitude(), request.longitude(), request.from().atZone(ZoneOffset.UTC).toLocalDate(), request.to().atZone(ZoneOffset.UTC).toLocalDate());
        if (forecast == null || forecast.hourly() == null) throw new IllegalStateException("Open-Meteo response has no hourly data");
        var hourly = forecast.hourly(); var result = new ArrayList<WeatherObservation>();
        for (var entry : hourly.values().entrySet()) {
            if (request.parameterCodes() != null && !request.parameterCodes().isEmpty() && !request.parameterCodes().contains(entry.getKey())) continue;
            var times = hourly.time(); var values = entry.getValue();
            for (int i = 0; i < Math.min(times.size(), values.size()); i++) {
                if (values.get(i) == null) continue;
                Instant at = Instant.parse(times.get(i) + ":00Z");
                if (at.isBefore(request.from()) || at.isAfter(request.to())) continue;
                String unit = switch (entry.getKey()) { case "AIR_TEMPERATURE" -> "°C"; case "RELATIVE_HUMIDITY" -> "%"; default -> "hPa"; };
                String kind = at.isAfter(Instant.now()) ? "FORECAST" : "OBSERVATION";
                result.add(new WeatherObservation("open-meteo", "open-meteo:" + at + ":" + entry.getKey(), entry.getKey(), BigDecimal.valueOf(values.get(i)), unit, at, request.latitude(), request.longitude(), DataQuality.VALID, kind, "Open-Meteo"));
            }
        }
        return List.copyOf(result);
    }
}
