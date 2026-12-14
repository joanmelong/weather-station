package edu.weatherstation.export.application;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.springframework.stereotype.Component;

import edu.weatherstation.history.application.MeasurementView;

@Component
public class XlsMeasurementExportStrategy implements MeasurementExportStrategy {
    private static final String[] HEADERS = {"Measurement ID", "Source", "Parameter", "Value", "Unit",
            "Observed at (UTC)", "Data kind", "Quality", "Provider", "Latitude", "Longitude"};

    @Override public String format() { return "xls"; }
    @Override public String mediaType() { return "application/vnd.ms-excel"; }
    @Override public String extension() { return "xls"; }

    @Override public byte[] write(List<MeasurementView> measurements) throws IOException {
        try (var workbook = new HSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Measurements");
            sheet.createFreezePane(0, 1);
            var headerStyle = workbook.createCellStyle();
            var font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var header = sheet.createRow(0);
            for (int column = 0; column < HEADERS.length; column++) {
                var cell = header.createCell(column);
                cell.setCellValue(HEADERS[column]);
                cell.setCellStyle(headerStyle);
            }
            sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0, Math.max(0, measurements.size()), 0, HEADERS.length - 1));
            int rowIndex = 1;
            for (MeasurementView measurement : measurements) {
                var row = sheet.createRow(rowIndex++);
                setText(row, 0, measurement.id().toString());
                setText(row, 1, measurement.sourceCode());
                setText(row, 2, measurement.parameterCode());
                row.createCell(3).setCellValue(measurement.value().doubleValue());
                setText(row, 4, measurement.unit());
                setText(row, 5, measurement.observedAt().toString());
                setText(row, 6, measurement.dataKind());
                setText(row, 7, measurement.quality());
                setText(row, 8, measurement.provider());
                setNumber(row, 9, measurement.latitude());
                setNumber(row, 10, measurement.longitude());
            }
            int[] widths = {38, 18, 24, 14, 13, 27, 18, 16, 28, 14, 14};
            for (int column = 0; column < widths.length; column++) sheet.setColumnWidth(column, widths[column] * 256);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private static void setText(org.apache.poi.ss.usermodel.Row row, int column, String value) {
        row.createCell(column).setCellValue(value == null ? "" : value);
    }

    private static void setNumber(org.apache.poi.ss.usermodel.Row row, int column, Double value) {
        if (value != null) row.createCell(column).setCellValue(value);
    }
}
