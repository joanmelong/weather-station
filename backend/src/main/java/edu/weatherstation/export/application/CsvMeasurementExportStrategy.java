package edu.weatherstation.export.application;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.stereotype.Component;

import edu.weatherstation.history.application.MeasurementView;

@Component
public class CsvMeasurementExportStrategy implements MeasurementExportStrategy {
    private static final String[] HEADERS = {"measurement_id", "source", "parameter", "value", "unit",
            "observed_at_utc", "data_kind", "quality", "provider", "latitude", "longitude"};

    @Override public String format() { return "csv"; }
    @Override public String mediaType() { return "text/csv"; }
    @Override public String extension() { return "csv"; }

    @Override public byte[] write(List<MeasurementView> measurements) {
        var csv = new StringBuilder("\uFEFF");
        appendRow(csv, List.of(HEADERS));
        for (MeasurementView measurement : measurements) {
            appendRow(csv, List.of(measurement.id().toString(), safeText(measurement.sourceCode()),
                    safeText(measurement.parameterCode()), measurement.value().toPlainString(),
                    safeText(measurement.unit()), measurement.observedAt().toString(),
                    safeText(measurement.dataKind()), safeText(measurement.quality()),
                    safeText(measurement.provider()), value(measurement.latitude()), value(measurement.longitude())));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendRow(StringBuilder target, List<String> fields) {
        for (int index = 0; index < fields.size(); index++) {
            if (index > 0) target.append(',');
            target.append('"').append(fields.get(index).replace("\"", "\"\"")).append('"');
        }
        target.append("\r\n");
    }

    private static String value(Object value) { return value == null ? "" : value.toString(); }

    /** Prevent spreadsheet software from evaluating provider-controlled text as a formula. */
    private static String safeText(String value) {
        if (value == null) return "";
        return value.matches("^[\\t\\r ]*[=+@-].*") ? "'" + value : value;
    }
}
