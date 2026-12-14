package edu.weatherstation.notification.infrastructure;

import edu.weatherstation.device.application.port.out.DeviceRepository;
import edu.weatherstation.notification.application.MeasurementNotification;
import edu.weatherstation.notification.application.MeasurementObserver;
import edu.weatherstation.notification.application.RealtimeFrame;
import org.springframework.stereotype.Component;

@Component
public class WebSocketMeasurementObserver implements MeasurementObserver {
    private final DeviceRepository devices;
    private final WebSocketRegistry registry;

    public WebSocketMeasurementObserver(DeviceRepository devices, WebSocketRegistry registry) {
        this.devices = devices;
        this.registry = registry;
    }

    @Override
    public void onMeasurementCreated(MeasurementNotification event) {
        var recipients = devices.activeSubscribers(event.measurement().parameterCode());
        RealtimeFrame frame = RealtimeFrame.measurement(event);
        for (var deviceId : recipients) registry.publish(deviceId, frame);
    }
}
