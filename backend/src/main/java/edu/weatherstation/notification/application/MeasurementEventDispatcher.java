package edu.weatherstation.notification.application;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class MeasurementEventDispatcher {
    private final List<MeasurementObserver> observers;
    public MeasurementEventDispatcher(List<MeasurementObserver> observers) { this.observers = List.copyOf(observers); }

    public void dispatch(MeasurementNotification notification) {
        for (MeasurementObserver observer : observers) observer.onMeasurementCreated(notification);
    }
}
