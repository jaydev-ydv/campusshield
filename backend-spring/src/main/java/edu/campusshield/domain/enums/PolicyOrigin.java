package edu.campusshield.domain.enums;

public enum PolicyOrigin implements PostgresEnum {
    PROTOTYPE_DEFAULT("prototype_default"),
    INSTITUTIONAL_REQUIREMENT("institutional_requirement"),
    REGULATORY("regulatory");

    private final String value;

    PolicyOrigin(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
