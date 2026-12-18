package edu.campusshield.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.enums.StorageBackend;
import edu.campusshield.exception.ApiException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SupabaseStorageProviderTest {

    private static final String SUPABASE_URL = "https://demo-project.supabase.co";
    private static final String SECRET_KEY = "sb_secret_test_key_never_logged";
    private static final String BUCKET = "campusshield-evidence";

    private MockRestServiceServer mockServer;
    private SupabaseStorageProvider provider;
    private CampusShieldProperties properties;

    @BeforeEach
    void setUp() {
        properties = new CampusShieldProperties();
        properties.getStorage().setProvider("supabase");
        properties.getSupabase().setUrl(SUPABASE_URL);
        properties.getSupabase().setSecretKey(SECRET_KEY);
        properties.getSupabase().setBucket(BUCKET);

        RestClient.Builder builder = RestClient.builder().baseUrl(SUPABASE_URL + "/storage/v1");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();
        provider = new SupabaseStorageProvider(client, properties);
    }

    @Test
    void startupValidationFailsWhenSupabaseUrlMissing() {
        CampusShieldProperties bad = new CampusShieldProperties();
        bad.getStorage().setProvider("supabase");
        bad.getSupabase().setUrl("");
        bad.getSupabase().setSecretKey(SECRET_KEY);

        StorageConfig cfg = new StorageConfig();
        assertThatThrownBy(() -> cfg.supabaseStorageRestClient(RestClient.builder(), bad))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SUPABASE_URL");
    }

    @Test
    void startupValidationFailsWhenSupabaseSecretKeyMissing() {
        CampusShieldProperties bad = new CampusShieldProperties();
        bad.getStorage().setProvider("supabase");
        bad.getSupabase().setUrl(SUPABASE_URL);
        bad.getSupabase().setSecretKey("   ");

        StorageConfig cfg = new StorageConfig();
        assertThatThrownBy(() -> cfg.supabaseStorageRestClient(RestClient.builder(), bad))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SUPABASE_SECRET_KEY");
    }

    @Test
    void startupValidationFailsForUnknownStorageProvider() {
        CampusShieldProperties bad = new CampusShieldProperties();
        bad.getStorage().setProvider("s3");

        StorageConfig cfg = new StorageConfig();
        assertThatThrownBy(() -> cfg.validatedStorageProvider(bad))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unknown STORAGE_PROVIDER");
    }

    @Test
    void putUploadsObjectWithSecretKeyAndNoUpsert() {
        byte[] payload = new byte[] {1, 2, 3, 4};
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/evidence/abc123.jpg"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET_KEY))
                .andExpect(header("apikey", SECRET_KEY))
                .andExpect(header("x-upsert", "false"))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, "image/jpeg"))
                .andExpect(content().bytes(payload))
                .andRespond(withSuccess("{\"Key\":\"campusshield-evidence/evidence/abc123.jpg\"}",
                        MediaType.APPLICATION_JSON));

        provider.put("evidence/abc123.jpg", payload, "image/jpeg");

        assertThat(provider.backend()).isEqualTo(StorageBackend.LOCAL);
        mockServer.verify();
    }

    @Test
    void putRejectsPathTraversal() {
        assertThatThrownBy(() -> provider.put("../secrets.txt", new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void putMapsSupabaseAuthFailureTo503WithoutLeakingSecret() {
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/evidence/abc123.jpg"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withUnauthorizedRequest());

        assertThatThrownBy(() -> provider.put("evidence/abc123.jpg", new byte[] {1, 2}, "image/jpeg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(apiEx.getMessage()).doesNotContain(SECRET_KEY);
                });
        mockServer.verify();
    }

    @Test
    void putMapsConflictTo409() {
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/evidence/abc123.jpg"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        assertThatThrownBy(() -> provider.put("evidence/abc123.jpg", new byte[] {1, 2}, "image/jpeg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
        mockServer.verify();
    }

    @Test
    void getDownloadsPrivateObjectBytesViaAuthenticatedEndpoint() {
        byte[] expected = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/authenticated/" + BUCKET + "/evidence/abc123.jpg"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET_KEY))
                .andExpect(header("apikey", SECRET_KEY))
                .andRespond(withSuccess(expected, MediaType.IMAGE_JPEG));

        byte[] actual = provider.get("evidence/abc123.jpg");

        assertThat(actual).isEqualTo(expected);
        mockServer.verify();
    }

    @Test
    void getMapsMissingObjectTo404AndServerErrorTo503() {
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/authenticated/" + BUCKET + "/evidence/missing.jpg"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withResourceNotFound());

        assertThatThrownBy(() -> provider.get("evidence/missing.jpg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        mockServer.reset();
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/authenticated/" + BUCKET + "/evidence/down.jpg"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());

        assertThatThrownBy(() -> provider.get("evidence/down.jpg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        mockServer.verify();
    }

    @Test
    void getMapsNetworkTimeoutTo503() {
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/authenticated/" + BUCKET + "/evidence/slow.jpg"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(request -> {
                    throw new IOException("Read timed out", new SocketTimeoutException("timeout"));
                });

        assertThatThrownBy(() -> provider.get("evidence/slow.jpg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        mockServer.verify();
    }

    @Test
    void deleteRemovesObjectAndTreats404AsIdempotentFalse() {
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/evidence/abc123.jpg"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET_KEY))
                .andExpect(header("apikey", SECRET_KEY))
                .andRespond(withSuccess());

        assertThat(provider.delete("evidence/abc123.jpg")).isTrue();
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/evidence/missing.jpg"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withResourceNotFound());

        assertThat(provider.delete("evidence/missing.jpg")).isFalse();
        mockServer.verify();
    }

    @Test
    void deletePropagates5xxAs503() {
        mockServer.expect(requestTo(SUPABASE_URL + "/storage/v1/object/" + BUCKET + "/evidence/err.jpg"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withServerError());

        assertThatThrownBy(() -> provider.delete("evidence/err.jpg"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        mockServer.verify();
    }
}
