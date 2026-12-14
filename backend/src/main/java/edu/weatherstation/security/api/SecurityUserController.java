package edu.weatherstation.security.api;

import edu.weatherstation.security.application.UserAccountService;
import edu.weatherstation.security.domain.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/security/users")
public class SecurityUserController {
    private final UserAccountService users;
    public SecurityUserController(UserAccountService users) { this.users = users; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedUser create(@Valid @RequestBody CreateUser request) {
        users.create(request.username(), request.password(), request.role());
        return new CreatedUser(request.username(), request.role().name());
    }

    public record CreateUser(@NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,120}") String username,
            @NotBlank @Size(min = 12, max = 128) String password, @NotNull UserRole role) {}
    public record CreatedUser(String username, String role) {}
}
