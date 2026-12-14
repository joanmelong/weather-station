package edu.weatherstation.measurement.application;

import java.util.UUID;

public record IngestionResult(UUID measurementId, boolean duplicate) {}
