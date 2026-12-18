package edu.campusshield.domain.enums;

public enum LocationResolution implements PostgresEnum {
    CORROBORATED("corroborated"),
    APPROXIMATE("approximate"),
    CONFLICTING("conflicting"),
    UNRESOLVED("unresolved");

    private final String value;

    LocationResolution(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
