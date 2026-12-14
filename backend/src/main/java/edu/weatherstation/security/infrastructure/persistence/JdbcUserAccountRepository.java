package edu.weatherstation.security.infrastructure.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import edu.weatherstation.security.application.port.out.UserAccountRepository;

@Repository
public class JdbcUserAccountRepository implements UserAccountRepository {
    private final JdbcTemplate jdbc;
    public JdbcUserAccountRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public boolean existsByUsername(String username) {
        Boolean exists = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM app_user WHERE username=?)", Boolean.class, username);
        return Boolean.TRUE.equals(exists);
    }

    @Override public void create(String username, String passwordHash, String role) {
        jdbc.update("INSERT INTO app_user(username,password_hash,role,enabled) VALUES (?,?,?,TRUE)", username, passwordHash, role);
    }
}
