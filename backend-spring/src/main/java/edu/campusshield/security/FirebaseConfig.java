package edu.campusshield.security;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.storage.Bucket;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.cloud.StorageClient;
import edu.campusshield.config.CampusShieldProperties;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean
    public FirebaseApp firebaseApp(CampusShieldProperties properties) throws IOException {
        String projectId = properties.getFirebase().getProjectId();
        if (projectId == null || projectId.isBlank()) {
            throw new IllegalStateException(
                    "FIREBASE_PROJECT_ID is required. Set it in your environment before starting CampusShield.");
        }

        String appName = "campusshield-" + projectId;
        for (FirebaseApp existing : FirebaseApp.getApps()) {
            if (appName.equals(existing.getName())) {
                return existing;
            }
        }

        GoogleCredentials credentials = resolveCredentials(properties);
        FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(credentials)
                .setProjectId(projectId)
                .build();

        FirebaseApp app = FirebaseApp.initializeApp(options, appName);
        log.info("Firebase Admin SDK initialised for project {}", projectId);
        return app;
    }

    @Bean
    public FirebaseAuth firebaseAuth(FirebaseApp firebaseApp) {
        return FirebaseAuth.getInstance(firebaseApp);
    }

    @Bean
    @ConditionalOnProperty(name = "campusshield.storage.provider", havingValue = "firebase")
    public Bucket firebaseStorageBucket(FirebaseApp firebaseApp, CampusShieldProperties properties) {
        String bucketName = properties.getFirebase().getStorageBucket();
        if (bucketName == null || bucketName.isBlank()) {
            throw new IllegalStateException(
                    "FIREBASE_STORAGE_BUCKET is required when STORAGE_PROVIDER=firebase.");
        }
        return StorageClient.getInstance(firebaseApp).bucket(bucketName);
    }

    private GoogleCredentials resolveCredentials(CampusShieldProperties properties) throws IOException {
        String json = properties.getFirebase().getCredentialsJson();
        if (json != null && !json.isBlank()) {
            return GoogleCredentials.fromStream(
                    new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        }

        String pathStr = properties.getFirebase().getCredentialsPath();
        if (pathStr != null && !pathStr.isBlank()) {
            Path path = Path.of(pathStr);
            if (!Files.isRegularFile(path)) {
                throw new IllegalStateException(
                        "FIREBASE_CREDENTIALS_PATH does not exist: " + path.toAbsolutePath());
            }
            try (FileInputStream stream = new FileInputStream(path.toFile())) {
                return GoogleCredentials.fromStream(stream);
            }
        }

        try {
            return GoogleCredentials.getApplicationDefault();
        } catch (IOException ex) {
            if (properties.getFirebase().isCheckRevoked()) {
                throw new IllegalStateException(
                        "Firebase credentials are required when FIREBASE_CHECK_REVOKED=true.", ex);
            }
            log.info("No Firebase service-account file configured; using public-key ID token verification.");
            return GoogleCredentials.create(null);
        }
    }
}
