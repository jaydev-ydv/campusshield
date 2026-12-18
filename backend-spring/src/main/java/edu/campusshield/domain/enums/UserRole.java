package edu.campusshield.domain.enums;

public enum UserRole implements PostgresEnum {
    STUDENT("student"),
    SECURITY("security"),
    ICC("icc"),
    ADMIN("admin");

    private final String value;

    UserRole(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }

    public boolean isAuthority() {
        return this != STUDENT;
    }

    public static UserRole fromValue(String raw) {
        return PostgresEnum.fromValue(UserRole.class, raw);
    }
}
