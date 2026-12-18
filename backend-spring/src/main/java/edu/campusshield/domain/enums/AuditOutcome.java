package edu.campusshield.domain.enums;

public enum AuditOutcome implements PostgresEnum {
    SUCCESS("success"),
    DENIED("denied"),
    ERROR("error");

    private final String value;

    AuditOutcome(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
