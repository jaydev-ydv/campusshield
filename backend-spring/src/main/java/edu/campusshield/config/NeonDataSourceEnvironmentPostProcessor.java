package edu.campusshield.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

/**
 * Translates a standard libpq/Neon {@code DATABASE_URL} ({@code postgresql://user:pass@host/db?...})
 * into Spring Boot's {@code spring.datasource.*} properties when {@code SPRING_DATASOURCE_URL}
 * is not explicitly set.
 */
public class NeonDataSourceEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "campusshieldNeonDatabaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String explicitJdbcUrl = environment.getProperty("SPRING_DATASOURCE_URL");
        if (StringUtils.hasText(explicitJdbcUrl)) {
            return;
        }
        String rawDatabaseUrl = environment.getProperty("DATABASE_URL");
        if (!StringUtils.hasText(rawDatabaseUrl)) {
            return;
        }
        Map<String, Object> parsed = parseDatabaseUrl(rawDatabaseUrl.trim());
        if (!parsed.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, parsed));
        }
    }

    static Map<String, Object> parseDatabaseUrl(String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) {
            return Map.of();
        }
        if (rawUrl.startsWith("jdbc:postgresql://")) {
            return Map.of("spring.datasource.url", rawUrl);
        }
        if (!rawUrl.startsWith("postgresql://") && !rawUrl.startsWith("postgres://")) {
            return Map.of();
        }

        URI uri = URI.create(rawUrl);
        String host = uri.getHost();
        if (!StringUtils.hasText(host)) {
            throw new IllegalStateException("DATABASE_URL must contain a valid PostgreSQL host.");
        }

        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(host);
        if (uri.getPort() > 0) {
            jdbc.append(':').append(uri.getPort());
        }
        String path = uri.getRawPath();
        jdbc.append(StringUtils.hasText(path) ? path : "/postgres");
        if (StringUtils.hasText(uri.getRawQuery())) {
            jdbc.append('?').append(uri.getRawQuery());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("spring.datasource.url", jdbc.toString());

        String userInfo = uri.getRawUserInfo();
        if (StringUtils.hasText(userInfo)) {
            int colon = userInfo.indexOf(':');
            if (colon >= 0) {
                result.put("spring.datasource.username", decode(userInfo.substring(0, colon)));
                result.put("spring.datasource.password", decode(userInfo.substring(colon + 1)));
            } else {
                result.put("spring.datasource.username", decode(userInfo));
            }
        }
        return result;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
