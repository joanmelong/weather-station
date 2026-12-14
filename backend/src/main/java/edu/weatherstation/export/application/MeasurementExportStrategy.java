package edu.weatherstation.export.application;

import java.io.IOException;
import java.util.List;

import edu.weatherstation.history.application.MeasurementView;

public interface MeasurementExportStrategy {
    String format();
    String mediaType();
    String extension();
    byte[] write(List<MeasurementView> measurements) throws IOException;
}
