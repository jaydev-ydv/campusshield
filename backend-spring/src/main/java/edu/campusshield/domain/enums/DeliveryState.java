package edu.campusshield.domain.enums;

public enum DeliveryState implements PostgresEnum {
    PENDING("pending"),
    SENT("sent"),
    FAILED("failed"),
    SUPPRESSED("suppressed");

    private final String value;

    DeliveryState(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
