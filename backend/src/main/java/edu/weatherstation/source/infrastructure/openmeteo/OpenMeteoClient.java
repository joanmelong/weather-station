package edu.weatherstation.source.infrastructure.openmeteo;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OpenMeteoClient {
    private final RestClient client;

    public OpenMeteoClient(OpenMeteoProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.client = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory).build();
    }

    public Forecast fetch(double latitude, double longitude, LocalDate from, LocalDate to) {
        RuntimeException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return client.get().uri(uri -> uri.path("/forecast")
                        .queryParam("latitude", latitude).queryParam("longitude", longitude)
                        .queryParam("hourly", "temperature_2m,relative_humidity_2m,surface_pressure")
                        .queryParam("start_date", from).queryParam("end_date", to)
                        .queryParam("timezone", "UTC").build()).retrieve().body(Forecast.class);
            } catch (RuntimeException ex) {
                last = ex;
                if (attempt < 2) try { Thread.sleep(200L << attempt); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new IllegalStateException("Open-Meteo request interrupted", interrupted); }
            }
        }
        throw new IllegalStateException("Open-Meteo unavailable after bounded retries", last);
    }

    public record Forecast(Hourly hourly) {}
    public record Hourly(java.util.List<String> time, java.util.List<Double> temperature_2m,
            java.util.List<Double> relative_humidity_2m, java.util.List<Double> surface_pressure) {
        public Map<String, java.util.List<Double>> values() {
            var values = new java.util.LinkedHashMap<String, java.util.List<Double>>();
            values.put("AIR_TEMPERATURE", temperature_2m);
            values.put("RELATIVE_HUMIDITY", relative_humidity_2m);
            values.put("AIR_PRESSURE", surface_pressure);
            return values;
        }
    }
}
