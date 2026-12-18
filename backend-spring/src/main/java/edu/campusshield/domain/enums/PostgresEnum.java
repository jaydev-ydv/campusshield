package edu.campusshield.domain.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public interface PostgresEnum {
    @JsonValue
    String pgValue();

    static <E extends Enum<E> & PostgresEnum> E fromValue(Class<E> type, String raw) {
        if (raw == null) {
            return null;
        }
        for (E constant : type.getEnumConstants()) {
            if (constant.pgValue().equals(raw)) {
                return constant;
            }
        }
        throw new IllegalArgumentException("Unknown " + type.getSimpleName() + ": " + raw);
    }
}
