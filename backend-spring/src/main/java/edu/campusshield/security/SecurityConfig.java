package edu.campusshield.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.campusshield.config.CampusShieldProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final FirebaseAuthenticationFilter firebaseFilter;
    private final CampusShieldProperties properties;
    private final ObjectMapper objectMapper;

    public SecurityConfig(
            FirebaseAuthenticationFilter firebaseFilter,
            CampusShieldProperties properties,
            ObjectMapper objectMapper) {
        this.firebaseFilter = firebaseFilter;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> writeEnvelope(
                                req, res, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                                "Authentication is required for this endpoint."))
                        .accessDeniedHandler((req, res, deniedEx) -> writeEnvelope(
                                req, res, HttpStatus.FORBIDDEN, "FORBIDDEN",
                                "You do not have access to this resource.")))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/",
                                "/api/health",
                                "/api/v1/health",
                                "/api/v1/health/db").permitAll()
                        // Order matters: /reports/mine and /evidence/config require auth;
                        // /reports/{publicRef} and /evidence/{id} allow X-Report-Token anonymous access.
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/mine").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/evidence/config").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/evidence/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register")
                                .hasAnyRole("PRE_REGISTER", "STUDENT", "SECURITY", "ICC", "ADMIN")
                        .anyRequest().hasAnyRole("STUDENT", "SECURITY", "ICC", "ADMIN"))
                .addFilterBefore(firebaseFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> normalizedOrigins = properties.getCorsAllowedOrigins().stream()
                .map(origin -> origin == null ? "" : origin.trim().replaceAll("/+$", ""))
                .filter(origin -> !origin.isEmpty())
                .toList();
        config.setAllowedOrigins(normalizedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "Authorization", "X-Request-ID", "X-Report-Token"));
        config.setExposedHeaders(List.of("X-Request-ID"));
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    private void writeEnvelope(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String code,
            String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getOutputStream(),
                Map.of("error", Map.of(
                        "code", code,
                        "message", message,
                        "request_id", RequestIdFilter.currentRequestId(request))));
    }
}
