package edu.weatherstation.history.application;

import java.time.Instant;

public record SourceFreshness(String sourceCode, boolean enabled, String state, Instant latestMeasurementAt,
                              long staleAfterSeconds) {
}
