package edu.campusshield.domain.enums;

public enum RiskBand implements PostgresEnum {
    LOW("low"),
    MODERATE("moderate"),
    HIGH("high"),
    CRITICAL("critical");

    private final String value;

    RiskBand(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
