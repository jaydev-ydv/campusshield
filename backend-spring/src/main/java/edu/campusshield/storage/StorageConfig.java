package edu.campusshield.storage;

import edu.campusshield.config.CampusShieldProperties;
import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class StorageConfig {

    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("supabase", "firebase", "memory");
    private static final Pattern SAFE_BUCKET = Pattern.compile("^[a-z0-9][a-z0-9._-]{1,61}[a-z0-9]$");

    @Bean
    public String validatedStorageProvider(CampusShieldProperties properties) {
        String provider = properties.getStorage().getProvider();
        if (provider == null || !SUPPORTED_PROVIDERS.contains(provider.trim().toLowerCase())) {
            throw new IllegalStateException(
                    "Unknown STORAGE_PROVIDER '" + provider + "'. Expected one of: supabase, firebase, memory.");
        }
        return provider.trim().toLowerCase();
    }

    @Bean
    @ConditionalOnProperty(name = "campusshield.storage.provider", havingValue = "supabase", matchIfMissing = true)
    public RestClient supabaseStorageRestClient(
            RestClient.Builder builder,
            CampusShieldProperties properties) {
        CampusShieldProperties.Supabase cfg = properties.getSupabase();
        String url = cfg.getUrl() != null ? cfg.getUrl().trim() : "";
        if (url.isEmpty() || (!url.startsWith("https://") && !url.startsWith("http://"))) {
            throw new IllegalStateException(
                    "SUPABASE_URL is required and must be a valid http(s) URL when STORAGE_PROVIDER=supabase.");
        }
        if (cfg.getSecretKey() == null || cfg.getSecretKey().isBlank()) {
            throw new IllegalStateException(
                    "SUPABASE_SECRET_KEY is required when STORAGE_PROVIDER=supabase.");
        }
        String bucket = cfg.getBucket() != null ? cfg.getBucket().trim() : "";
        if (bucket.isEmpty() || !SAFE_BUCKET.matcher(bucket).matches()) {
            throw new IllegalStateException(
                    "SUPABASE_BUCKET is invalid or missing when STORAGE_PROVIDER=supabase.");
        }

        String baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(cfg.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(cfg.getReadTimeoutMs()));

        return builder
                .baseUrl(baseUrl + "/storage/v1")
                .requestFactory(requestFactory)
                .build();
    }
}
