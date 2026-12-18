package edu.campusshield.domain.enums;

public enum MlTask implements PostgresEnum {
    CLASSIFICATION("classification"),
    SIMILARITY("similarity"),
    CLUSTERING("clustering"),
    RISK_SCORING("risk_scoring");

    private final String value;

    MlTask(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
