package edu.weatherstation.security.infrastructure;

import java.time.Instant;

import edu.weatherstation.shared.api.ApiError;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfiguration {
    @Bean PasswordEncoder passwordEncoder(BCryptPasswordHasher hasher) { return hasher.encoder(); }

    @Bean
    FilterRegistrationBean<ApiRequestLimitFilter> disableServletRegistration(ApiRequestLimitFilter filter) {
        var registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ApiRequestLimitFilter limits, ObjectMapper objectMapper) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.authenticationEntryPoint((request, response, exception) ->
                        writeError(objectMapper, request.getRequestURI(), response, 401, "UNAUTHORIZED", "Valid credentials are required")))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> writeError(objectMapper, request.getRequestURI(), response, 401, "UNAUTHORIZED", "Valid credentials are required"))
                        .accessDeniedHandler((request, response, exception) -> writeError(objectMapper, request.getRequestURI(), response, 403, "FORBIDDEN", "The authenticated role cannot perform this operation")))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/openapi.yaml", "/soap/*.wsdl").permitAll()
                        .requestMatchers("/api/v1/session").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/security/users").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/sources/**", "/api/v1/parameters", "/api/v1/measurements/**", "/api/v1/status")
                            .hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER", "API_CLIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/measurements")
                            .hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER", "API_CLIENT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/measurements").hasAnyRole("ADMIN", "OPERATOR", "API_CLIENT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/devices/activate").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/devices").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/devices/**").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/devices/*/revoke").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/devices/*/subscriptions/global").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/devices/*/subscriptions/global").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/realtime/tickets").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/realtime/events").hasAnyRole("ADMIN", "OPERATOR", "SUBSCRIBER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/realtime/outbox-status").hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers("/api/v1/security/**").hasRole("ADMIN")
                        .requestMatchers("/api/sources/**").hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(request -> request.getServletPath().equals("/ws/notifications")
                                && "websocket".equalsIgnoreCase(request.getHeader("Upgrade"))).permitAll()
                        .requestMatchers("/ws/**").authenticated()
                        .requestMatchers("/soap/**").authenticated()
                        .anyRequest().denyAll())
                .addFilterBefore(limits, BasicAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(ObjectMapper mapper, String path, jakarta.servlet.http.HttpServletResponse response,
            int status, String code, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        if (status == 401) response.setHeader("WWW-Authenticate", "Basic realm=\"weather-station\"");
        mapper.writeValue(response.getOutputStream(), new ApiError(Instant.now(), status, code, message, path));
    }
}
