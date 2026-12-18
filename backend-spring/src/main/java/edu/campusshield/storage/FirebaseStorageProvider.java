package edu.campusshield.storage;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.Bucket;
import edu.campusshield.domain.enums.StorageBackend;
import edu.campusshield.exception.ApiExceptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "campusshield.storage.provider", havingValue = "firebase")
public class FirebaseStorageProvider implements StorageProvider {

    private static final Logger log = LoggerFactory.getLogger(FirebaseStorageProvider.class);
    private final Bucket bucket;

    public FirebaseStorageProvider(Bucket bucket) {
        this.bucket = bucket;
    }

    @Override
    public StorageBackend backend() {
        return StorageBackend.FIREBASE_STORAGE;
    }

    @Override
    public void put(String path, byte[] data, String contentType) {
        try {
            bucket.create(path, data, contentType);
        } catch (Exception ex) {
            log.error("Evidence upload to Firebase Storage failed: {}", ex.getClass().getSimpleName());
            throw ApiExceptions.serviceUnavailable("Could not store the uploaded image.");
        }
    }

    @Override
    public byte[] get(String path) {
        try {
            Blob blob = bucket.get(path);
            if (blob == null) {
                throw ApiExceptions.serviceUnavailable("The image could not be retrieved.");
            }
            return blob.getContent();
        } catch (Exception ex) {
            log.error("Stored evidence could not be read: {}", ex.getClass().getSimpleName());
            throw ApiExceptions.serviceUnavailable("The image could not be retrieved.");
        }
    }

    @Override
    public boolean delete(String path) {
        try {
            Blob blob = bucket.get(path);
            return blob != null && blob.delete();
        } catch (Exception ex) {
            log.info("Storage delete found nothing to remove ({})", ex.getClass().getSimpleName());
            return false;
        }
    }
}
