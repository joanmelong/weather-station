package edu.weatherstation.application.facade;

import edu.weatherstation.application.query.WeatherQuery;
import edu.weatherstation.shared.domain.WeatherObservation;

import java.util.List;

/** Stable application boundary for transport adapters such as REST and SOAP. */
public interface WeatherStationFacade {

    List<WeatherObservation> getObservations(WeatherQuery query);
}
