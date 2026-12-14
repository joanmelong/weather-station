package edu.weatherstation.security.application.port.out;

public interface PasswordHasher {
    String hash(String rawPassword);
}
