package edu.campusshield.domain.enums;

public enum ReporterRelationship implements PostgresEnum {
    AFFECTED("affected"),
    WITNESS("witness"),
    THIRD_PARTY("third_party");

    private final String value;

    ReporterRelationship(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }

    public static ReporterRelationship fromValue(String raw) {
        return PostgresEnum.fromValue(ReporterRelationship.class, raw);
    }
}
