package edu.campusshield.storage;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.enums.StorageBackend;
import edu.campusshield.exception.ApiExceptions;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Private Supabase Storage provider communicating over the Supabase Storage REST API.
 * Uses the backend-only SUPABASE_SECRET_KEY and never exposes public or signed URLs.
 */
@Component
@ConditionalOnProperty(name = "campusshield.storage.provider", havingValue = "supabase", matchIfMissing = true)
public class SupabaseStorageProvider implements StorageProvider {

    private static final Logger log = LoggerFactory.getLogger(SupabaseStorageProvider.class);
    private static final Pattern SAFE_OBJECT_PATH = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9/._-]*$");

    private final RestClient restClient;
    private final String secretKey;
    private final String bucket;

    public SupabaseStorageProvider(
            RestClient supabaseStorageRestClient,
            CampusShieldProperties properties) {
        this.restClient = supabaseStorageRestClient;
        this.secretKey = properties.getSupabase().getSecretKey().trim();
        this.bucket = properties.getSupabase().getBucket().trim();
    }

    @Override
    public StorageBackend backend() {
        // Preserves existing PostgreSQL public.storage_backend enum ('firebase_storage', 'local')
        // without requiring a schema migration.
        return StorageBackend.LOCAL;
    }

    @Override
    public void put(String path, byte[] data, String contentType) {
        String safePath = validatePath(path);
        if (data == null || data.length == 0) {
            throw ApiExceptions.validation("Cannot upload empty evidence payload.");
        }
        try {
            restClient.post()
                    .uri("/object/{bucket}/" + safePath, bucket)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                    .header("apikey", secretKey)
                    .header("x-upsert", "false")
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(data)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == HttpStatus.CONFLICT.value()) {
                log.warn("Supabase Storage refused duplicate object path (status={})", status);
                throw ApiExceptions.conflict("Evidence storage path collision; please retry.");
            }
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                log.error("Supabase Storage authentication failed during upload (status={})", status);
                throw ApiExceptions.serviceUnavailable("Evidence storage authentication failed.");
            }
            log.error("Supabase Storage upload failed (status={})", status);
            throw ApiExceptions.serviceUnavailable("Could not store the uploaded image.");
        } catch (RestClientException ex) {
            log.error("Supabase Storage unreachable during upload: {}", ex.getClass().getSimpleName());
            throw ApiExceptions.serviceUnavailable("Could not store the uploaded image right now.");
        }
    }

    @Override
    public byte[] get(String path) {
        String safePath = validatePath(path);
        try {
            byte[] body = restClient.get()
                    .uri("/object/authenticated/{bucket}/" + safePath, bucket)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                    .header("apikey", secretKey)
                    .retrieve()
                    .body(byte[].class);
            if (body == null || body.length == 0) {
                throw ApiExceptions.serviceUnavailable("The image could not be retrieved.");
            }
            return body;
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == HttpStatus.NOT_FOUND.value()) {
                log.warn("Stored evidence object missing in Supabase Storage (status=404)");
                throw ApiExceptions.notFound("No such evidence.");
            }
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                log.error("Supabase Storage authentication failed during download (status={})", status);
                throw ApiExceptions.serviceUnavailable("Evidence storage authentication failed.");
            }
            log.error("Supabase Storage download failed (status={})", status);
            throw ApiExceptions.serviceUnavailable("The image could not be retrieved.");
        } catch (RestClientException ex) {
            log.error("Supabase Storage unreachable during download: {}", ex.getClass().getSimpleName());
            throw ApiExceptions.serviceUnavailable("The image could not be retrieved.");
        }
    }

    @Override
    public boolean delete(String path) {
        String safePath = validatePath(path);
        try {
            restClient.delete()
                    .uri("/object/{bucket}/" + safePath, bucket)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                    .header("apikey", secretKey)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == HttpStatus.NOT_FOUND.value()) {
                log.info("Supabase Storage object already absent during delete");
                return false;
            }
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                log.error("Supabase Storage authentication failed during delete (status={})", status);
                throw ApiExceptions.serviceUnavailable("Evidence storage authentication failed.");
            }
            log.error("Supabase Storage delete failed (status={})", status);
            throw ApiExceptions.serviceUnavailable("Could not delete stored evidence.");
        } catch (RestClientException ex) {
            log.error("Supabase Storage unreachable during delete: {}", ex.getClass().getSimpleName());
            throw ApiExceptions.serviceUnavailable("Could not delete stored evidence.");
        }
    }

    static String validatePath(String path) {
        if (path == null || path.isBlank()) {
            throw ApiExceptions.validation("Storage path cannot be empty.");
        }
        String trimmed = path.trim();
        if (trimmed.startsWith("/") || trimmed.contains("\\") || trimmed.contains("..")
                || trimmed.contains("//") || !SAFE_OBJECT_PATH.matcher(trimmed).matches()) {
            throw ApiExceptions.validation("Invalid storage object path.");
        }
        return trimmed;
    }
}
