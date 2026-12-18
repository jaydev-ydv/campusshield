package edu.campusshield.domain.enums;

public enum ReportKind implements PostgresEnum {
    INCIDENT("incident"),
    CONCERN("concern");

    private final String value;

    ReportKind(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }

    public static ReportKind fromValue(String raw) {
        return PostgresEnum.fromValue(ReportKind.class, raw);
    }
}
