package edu.campusshield.exception;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;

public final class ApiExceptions {

    private ApiExceptions() {}

    public static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    public static ApiException validationField(String message, String field, String fieldError) {
        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                message,
                Map.of("fields", Map.of(field, List.of(fieldError))));
    }

    public static ApiException validationFields(String message, Map<String, List<String>> fields) {
        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                message,
                Map.of("fields", fields));
    }

    public static ApiException evidenceRejected(String message, String reason) {
        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "EVIDENCE_REJECTED",
                message,
                Map.of("reason", reason));
    }

    public static ApiException malformed(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", message);
    }

    public static ApiException unauthenticated(String message, String code) {
        return new ApiException(HttpStatus.UNAUTHORIZED, code, message);
    }

    public static ApiException unauthenticated(String message, String code, Map<String, Object> details) {
        return new ApiException(HttpStatus.UNAUTHORIZED, code, message, details);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public static ApiException conflict(String message, Map<String, Object> details) {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", message, details);
    }

    public static ApiException immutableState(String message) {
        return new ApiException(HttpStatus.CONFLICT, "IMMUTABLE_STATE", message);
    }

    public static ApiException quotaExceeded(String message, int limit, int used) {
        return new ApiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "QUOTA_EXCEEDED",
                message,
                Map.of("limit", limit, "used", used));
    }

    public static ApiException serviceUnavailable(String message) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", message);
    }
}
