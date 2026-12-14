package edu.weatherstation.export.application;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import edu.weatherstation.application.query.WeatherQuery;
import edu.weatherstation.history.application.MeasurementHistoryService;
import edu.weatherstation.history.application.MeasurementPage;
import edu.weatherstation.history.application.MeasurementView;

@Service
public class MeasurementExportService {
    public static final int DEFAULT_EXPORT_LIMIT = 1_000;
    public static final int MAX_EXPORT_LIMIT = 5_000;
    private static final int PAGE_SIZE = 200;

    private final MeasurementHistoryService history;
    private final Map<String, MeasurementExportStrategy> strategies;

    public MeasurementExportService(MeasurementHistoryService history, List<MeasurementExportStrategy> strategies) {
        this.history = history;
        this.strategies = strategies.stream().collect(Collectors.toUnmodifiableMap(
                strategy -> strategy.format().toLowerCase(Locale.ROOT), Function.identity()));
    }

    public ExportDocument export(String format, String source, String parameter, String dataKind, String quality,
            Instant from, Instant to, int limit, String sortBy, String direction,
            Double minLatitude, Double minLongitude, Double maxLatitude, Double maxLongitude) {
        if (limit < 1 || limit > MAX_EXPORT_LIMIT)
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_EXPORT_LIMIT);
        MeasurementExportStrategy strategy = strategies.get(format == null ? "" : format.toLowerCase(Locale.ROOT));
        if (strategy == null) throw new IllegalArgumentException("format must be csv or xls");

        var query = new WeatherQuery(source, parameter, dataKind, quality, from, to, 0, PAGE_SIZE,
                sortBy, direction, minLatitude, minLongitude, maxLatitude, maxLongitude);
        MeasurementPage first = history.search(query);
        if (first.totalElements() > limit)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Export matches " + first.totalElements() + " rows; reduce filters or increase limit (maximum " + MAX_EXPORT_LIMIT + ")");
        var rows = new java.util.ArrayList<>(first.content());
        for (int page = 1; rows.size() < first.totalElements(); page++) {
            rows.addAll(history.search(new WeatherQuery(source, parameter, dataKind, quality, from, to, page, PAGE_SIZE,
                    sortBy, direction, minLatitude, minLongitude, maxLatitude, maxLongitude)).content());
        }
        try {
            String fileName = "weather-measurements-" + Instant.now().toString().replace(':', '-') + "." + strategy.extension();
            return new ExportDocument(fileName, strategy.mediaType(), strategy.write(List.copyOf(rows)));
        } catch (IOException exception) {
            throw new IllegalStateException("Could not generate measurement export", exception);
        }
    }

    public record ExportDocument(String filename, String mediaType, byte[] content) {
        public ExportDocument { content = content.clone(); }
        @Override public byte[] content() { return content.clone(); }
    }
}
