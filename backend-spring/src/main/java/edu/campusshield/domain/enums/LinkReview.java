package edu.campusshield.domain.enums;

public enum LinkReview implements PostgresEnum {
    UNREVIEWED("unreviewed"),
    CONFIRMED("confirmed"),
    REJECTED("rejected");

    private final String value;

    LinkReview(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }
}
