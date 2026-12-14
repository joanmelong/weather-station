package edu.weatherstation.device.application.port.out;

public interface ActivationTokenHasher {
    String hash(String token);
}
