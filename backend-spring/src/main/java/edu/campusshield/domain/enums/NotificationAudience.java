package edu.campusshield.domain.enums;

public enum NotificationAudience implements PostgresEnum {
    USER("user"),
    ROLE("role"),
    ZONE("zone"),
    ALL_STUDENTS("all_students");

    private final String value;

    NotificationAudience(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
