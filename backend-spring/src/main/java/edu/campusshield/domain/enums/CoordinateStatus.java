package edu.campusshield.domain.enums;

public enum CoordinateStatus implements PostgresEnum {
    REQUIRED("required"),
    PROVISIONAL("provisional"),
    VERIFIED("verified");

    private final String value;

    CoordinateStatus(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
