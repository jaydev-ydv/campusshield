package edu.campusshield.storage;

import edu.campusshield.domain.enums.StorageBackend;

public interface StorageProvider {

    StorageBackend backend();

    void put(String path, byte[] data, String contentType);

    byte[] get(String path);

    boolean delete(String path);
}
