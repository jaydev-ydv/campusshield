package edu.campusshield.domain.enums;

public enum LinkType implements PostgresEnum {
    DUPLICATE("duplicate"),
    RELATED("related"),
    SAME_PATTERN("same_pattern");

    private final String value;

    LinkType(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
