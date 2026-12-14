package edu.weatherstation.security.infrastructure;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final JdbcTemplate jdbc;
    public DatabaseUserDetailsService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        var accounts = jdbc.query("SELECT username,password_hash,role,enabled FROM app_user WHERE username=?",
                (rs, row) -> User.withUsername(rs.getString("username")).password(rs.getString("password_hash"))
                        .disabled(!rs.getBoolean("enabled"))
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + rs.getString("role")))).build(), username);
        if (accounts.isEmpty()) throw new UsernameNotFoundException("Invalid credentials");
        return accounts.getFirst();
    }
}
