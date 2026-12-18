package edu.campusshield.storage;

import edu.campusshield.domain.enums.StorageBackend;
import edu.campusshield.exception.ApiExceptions;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "campusshield.storage.provider", havingValue = "memory")
public class InMemoryStorageProvider implements StorageProvider {

    private static final Logger log = LoggerFactory.getLogger(InMemoryStorageProvider.class);
    private final Map<String, byte[]> store = new ConcurrentHashMap<>();

    public InMemoryStorageProvider() {
        log.warn("IN-MEMORY EVIDENCE STORAGE active — uploaded images are lost on restart. Local dev only.");
    }

    @Override
    public StorageBackend backend() {
        return StorageBackend.LOCAL;
    }

    @Override
    public void put(String path, byte[] data, String contentType) {
        store.put(path, data);
    }

    @Override
    public byte[] get(String path) {
        byte[] data = store.get(path);
        if (data == null) {
            throw ApiExceptions.serviceUnavailable("The image could not be retrieved.");
        }
        return data;
    }

    @Override
    public boolean delete(String path) {
        return store.remove(path) != null;
    }
}
