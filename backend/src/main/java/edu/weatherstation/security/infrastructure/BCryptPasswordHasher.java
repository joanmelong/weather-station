package edu.weatherstation.security.infrastructure;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import edu.weatherstation.security.application.port.out.PasswordHasher;

@Component
public class BCryptPasswordHasher implements PasswordHasher {
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(12);
    @Override public String hash(String rawPassword) { return encoder.encode(rawPassword); }
    public PasswordEncoder encoder() { return encoder; }
}
