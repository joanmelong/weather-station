package edu.weatherstation.security.application.port.out;

public interface UserAccountRepository {
    boolean existsByUsername(String username);
    void create(String username, String passwordHash, String role);
}
