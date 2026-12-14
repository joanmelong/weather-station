package edu.weatherstation.source.domain;

import edu.weatherstation.shared.domain.WeatherObservation;

import java.util.List;

/** Port for external or simulated weather providers; implementations live in infrastructure. */
public interface WeatherSource {

    List<WeatherObservation> fetchObservations(WeatherSourceRequest request);
}
