package edu.campusshield.domain.enums;

public enum ModelFamily implements PostgresEnum {
    RULE_BASED("rule_based"),
    BASELINE("baseline"),
    TRANSFORMER("transformer");

    private final String value;

    ModelFamily(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
