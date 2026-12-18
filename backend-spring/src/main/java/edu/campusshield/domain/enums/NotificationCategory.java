package edu.campusshield.domain.enums;

public enum NotificationCategory implements PostgresEnum {
    STATUS_UPDATE("status_update"),
    ASSIGNMENT("assignment"),
    ALERT("alert"),
    SYSTEM("system");

    private final String value;

    NotificationCategory(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
