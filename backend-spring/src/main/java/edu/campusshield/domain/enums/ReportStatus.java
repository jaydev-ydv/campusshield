package edu.campusshield.domain.enums;

public enum ReportStatus implements PostgresEnum {
    SUBMITTED("submitted"),
    TRIAGED("triaged"),
    UNDER_REVIEW("under_review"),
    ACTION_TAKEN("action_taken"),
    RESOLVED("resolved"),
    CLOSED_NO_ACTION("closed_no_action"),
    DUPLICATE("duplicate"),
    WITHDRAWN("withdrawn");

    private final String value;

    ReportStatus(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }

    public boolean isTerminal() {
        return this == RESOLVED || this == CLOSED_NO_ACTION || this == DUPLICATE || this == WITHDRAWN;
    }

    public static ReportStatus fromValue(String raw) {
        return PostgresEnum.fromValue(ReportStatus.class, raw);
    }
}
