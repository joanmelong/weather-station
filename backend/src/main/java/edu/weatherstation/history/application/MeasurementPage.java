package edu.weatherstation.history.application;

import java.util.List;

public record MeasurementPage(List<MeasurementView> content, long totalElements, int page, int size, int totalPages) {
    public MeasurementPage {
        content = List.copyOf(content);
    }
}
