package edu.weatherstation.security.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import edu.weatherstation.security.application.UserAccountService;
import edu.weatherstation.security.application.port.out.UserAccountRepository;
import edu.weatherstation.security.domain.UserRole;

@Component
@Profile({"local", "test"})
public class BootstrapAdminRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);
    private final UserAccountRepository accounts;
    private final UserAccountService userService;
    private final String username;
    private final String password;

    public BootstrapAdminRunner(UserAccountRepository accounts, UserAccountService userService,
            @Value("${WEATHER_ADMIN_USERNAME:}") String username,
            @Value("${WEATHER_ADMIN_PASSWORD:}") String password) {
        this.accounts = accounts;
        this.userService = userService;
        this.username = username;
        this.password = password;
    }

    @Override public void run(ApplicationArguments args) {
        if ((username == null || username.isBlank()) && (password == null || password.isBlank())) {
            log.warn("No bootstrap administrator configured; set WEATHER_ADMIN_USERNAME and WEATHER_ADMIN_PASSWORD to create one.");
            return;
        }
        if (username == null || username.isBlank() || password == null || password.isBlank())
            throw new IllegalStateException("Both WEATHER_ADMIN_USERNAME and WEATHER_ADMIN_PASSWORD must be set");
        if (!accounts.existsByUsername(username)) {
            userService.create(username, password, UserRole.ADMIN);
            log.info("Created bootstrap administrator account '{}'.", username);
        }
    }
}
