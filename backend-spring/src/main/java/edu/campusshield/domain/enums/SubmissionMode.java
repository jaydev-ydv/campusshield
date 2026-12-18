package edu.campusshield.domain.enums;

public enum SubmissionMode implements PostgresEnum {
    IDENTIFIED("identified"),
    ANONYMOUS("anonymous");

    private final String value;

    SubmissionMode(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
