package edu.weatherstation.notification.application;

public interface MeasurementObserver {
    void onMeasurementCreated(MeasurementNotification notification);
}
