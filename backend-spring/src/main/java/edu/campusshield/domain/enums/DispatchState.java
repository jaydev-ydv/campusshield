package edu.campusshield.domain.enums;

public enum DispatchState implements PostgresEnum {
    PENDING("pending"),
    ACKNOWLEDGED("acknowledged"),
    DISPATCHED("dispatched"),
    ON_SCENE("on_scene"),
    STOOD_DOWN("stood_down"),
    CLOSED("closed");

    private final String value;

    DispatchState(String value) {
        this.value = value;
    }

    @Override
    public String pgValue() {
        return value;
    }

    public boolean isTerminal() {
        return this == STOOD_DOWN || this == CLOSED;
    }

    public static DispatchState fromValue(String raw) {
        return PostgresEnum.fromValue(DispatchState.class, raw);
    }
}
