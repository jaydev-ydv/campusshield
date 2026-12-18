package edu.campusshield.domain.enums;

public enum StorageBackend implements PostgresEnum {
    FIREBASE_STORAGE("firebase_storage"),
    LOCAL("local");

    private final String value;

    StorageBackend(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
