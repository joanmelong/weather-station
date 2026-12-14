package edu.weatherstation.security.application;

import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.security.application.port.out.PasswordHasher;
import edu.weatherstation.security.application.port.out.UserAccountRepository;
import edu.weatherstation.security.domain.UserRole;

@Service
public class UserAccountService {
    private final UserAccountRepository accounts;
    private final PasswordHasher passwordHasher;

    public UserAccountService(UserAccountRepository accounts, PasswordHasher passwordHasher) {
        this.accounts = accounts;
        this.passwordHasher = passwordHasher;
    }

    @Transactional
    public void create(String username, String rawPassword, UserRole role) {
        if (username == null || !username.matches("[A-Za-z0-9._-]{3,120}"))
            throw new IllegalArgumentException("username must be 3-120 letters, digits, dots, underscores, or hyphens");
        if (rawPassword == null || rawPassword.length() < 12 || rawPassword.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("password must be at least 12 characters and no more than 72 UTF-8 bytes");
        if (role == null) throw new IllegalArgumentException("role is required");
        if (accounts.existsByUsername(username)) throw new IllegalArgumentException("username already exists");
        accounts.create(username, passwordHasher.hash(rawPassword), role.name());
    }
}
