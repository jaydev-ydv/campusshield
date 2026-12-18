package edu.campusshield.domain.enums;

public enum ResolutionReason implements PostgresEnum {
    ACTION_TAKEN("action_taken"),
    NO_ACTION_WARRANTED("no_action_warranted"),
    INSUFFICIENT_INFORMATION("insufficient_information"),
    REFERRED_ELSEWHERE("referred_elsewhere"),
    DUPLICATE_OF_EXISTING_CASE("duplicate_of_existing_case"),
    WITHDRAWN_BY_REPORTER("withdrawn_by_reporter"),
    OTHER("other");

    private final String value;

    ResolutionReason(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }

    public static ResolutionReason fromValue(String raw) {
        return PostgresEnum.fromValue(ResolutionReason.class, raw);
    }
}
