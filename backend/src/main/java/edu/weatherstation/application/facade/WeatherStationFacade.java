package edu.weatherstation.application.facade;

import java.util.List;
import java.util.UUID;

import edu.weatherstation.application.query.WeatherQuery;
import edu.weatherstation.history.application.MeasurementPage;
import edu.weatherstation.history.application.MeasurementView;
import edu.weatherstation.history.application.SourceFreshness;
import edu.weatherstation.measurement.application.IngestionResult;
import edu.weatherstation.shared.domain.WeatherObservation;

/** Single application boundary shared by REST, SOAP, and internal callers. */
public interface WeatherStationFacade {
    MeasurementPage searchMeasurements(WeatherQuery query);
    List<MeasurementView> latestMeasurements(String sourceCode);
    MeasurementView getMeasurement(UUID id);
    SourceFreshness sourceStatus(String sourceCode);
    List<SourceFreshness> currentStatus();
    List<SourceView> listSources();
    List<ParameterView> listParameters();
    IngestionResult ingest(WeatherObservation observation);

    record SourceView(String code, String name, String type, String provider, String attribution, boolean enabled) {}
    record ParameterView(String code, String name, String canonicalUnit, String description, boolean enabled) {}
}
