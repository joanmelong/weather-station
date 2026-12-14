package edu.weatherstation.export.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.junit.jupiter.api.Test;

import edu.weatherstation.history.application.MeasurementView;

class CsvMeasurementExportStrategyTest {
    private final CsvMeasurementExportStrategy csv = new CsvMeasurementExportStrategy();
    private final XlsMeasurementExportStrategy xls = new XlsMeasurementExportStrategy();

    @Test
    void csvIsUtf8QuotedAndProtectsSpreadsheetFormulas() {
        var measurement = new MeasurementView(UUID.randomUUID(), "simulator", "AIR_TEMPERATURE",
                new BigDecimal("21.50"), "°C", Instant.parse("2026-12-14T10:00:00Z"),
                "SIMULATED", "VALID", "=WEBSERVICE(\"example.invalid\")", 40.4, -3.7);

        String result = new String(csv.write(List.of(measurement)), java.nio.charset.StandardCharsets.UTF_8);

        assertThat(result).startsWith("\uFEFF\"measurement_id\"");
        assertThat(result).contains("\"observed_at_utc\"")
                .contains("\"'=WEBSERVICE(\"\"example.invalid\"\")\"")
                .contains("\"21.50\",\"°C\",\"2026-12-14T10:00:00Z\"");
    }

    @Test
    void csvWithNoRowsStillContainsItsHeader() {
        String result = new String(csv.write(List.of()), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(result).startsWith("\uFEFF\"measurement_id\"")
                .contains("\"longitude\"\r\n");
        assertThat(result.split("\\r\\n")).hasSize(1);
    }

    @Test
    void xlsIsAnActualExcelWorkbookWithColumnNamesAndNumericValues() throws Exception {
        var measurement = new MeasurementView(UUID.randomUUID(), "simulator", "AIR_TEMPERATURE",
                new BigDecimal("21.5"), "°C", Instant.parse("2026-12-14T10:00:00Z"),
                "SIMULATED", "VALID", "Weather Station", 40.4, -3.7);

        try (var workbook = new HSSFWorkbook(new java.io.ByteArrayInputStream(xls.write(List.of(measurement))))) {
            var sheet = workbook.getSheet("Measurements");
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Measurement ID");
            assertThat(sheet.getRow(0).getCell(5).getStringCellValue()).isEqualTo("Observed at (UTC)");
            assertThat(sheet.getRow(1).getCell(3).getNumericCellValue()).isEqualTo(21.5);
            assertThat(sheet.getRow(1).getCell(4).getStringCellValue()).isEqualTo("°C");
        }
    }
}
