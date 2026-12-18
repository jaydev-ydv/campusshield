package edu.campusshield.controller;

import edu.campusshield.exception.ApiException;
import edu.campusshield.security.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(
            ApiException ex, HttpServletRequest request) {
        if (ex.getStatus().is5xxServerError()) {
            log.error("Application error: {}", ex.getMessage(), ex);
        }
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), ex.getDetails(), request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<Map<String, Object>> handleMalformed(
            Exception ex, HttpServletRequest request) {
        return build(
                HttpStatus.BAD_REQUEST,
                "MALFORMED_REQUEST",
                "The request body could not be parsed as JSON.",
                Map.of(),
                request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, Object>> handleMissingPart(
            MissingServletRequestPartException ex, HttpServletRequest request) {
        return build(
                HttpStatus.BAD_REQUEST,
                "MALFORMED_REQUEST",
                "Send the image as multipart form data in a 'file' field.",
                Map.of(),
                request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxSize(
            MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return build(
                HttpStatus.BAD_REQUEST,
                "EVIDENCE_REJECTED",
                "The image exceeds the maximum upload size.",
                Map.of("reason", "too_large"),
                request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return build(
                HttpStatus.METHOD_NOT_ALLOWED,
                "METHOD_NOT_ALLOWED",
                ex.getMessage(),
                Map.of(),
                request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleIntegrity(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        String detail = ex.getMostSpecificCause().getMessage();
        log.warn("Database integrity violation: {}", detail);
        if (detail != null) {
            if (detail.contains("ck_report_occurred_not_future")) {
                return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "occurred_at cannot be in the future.",
                        Map.of("constraint", "ck_report_occurred_not_future"), request);
            }
            if (detail.contains("ck_report_ongoing_requires_emergency")) {
                return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "is_ongoing may only be set on an emergency report.",
                        Map.of("constraint", "ck_report_ongoing_requires_emergency"), request);
            }
            if (detail.contains("ck_narrative_length")) {
                return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "The narrative must be between 10 and 8000 characters.",
                        Map.of("constraint", "ck_narrative_length"), request);
            }
            if (detail.contains("ck_report_anonymous_is_not_contactable")) {
                return build(HttpStatus.CONFLICT, "IMMUTABLE_STATE",
                        "An anonymous report cannot be marked contactable.",
                        Map.of("constraint", "ck_report_anonymous_is_not_contactable"), request);
            }
        }
        return build(
                HttpStatus.CONFLICT,
                "CONFLICT",
                "The request conflicts with existing data.",
                Map.of(),
                request);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDataAccess(
            DataAccessException ex, HttpServletRequest request) {
        log.error("Database access error", ex);
        return build(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SERVICE_UNAVAILABLE",
                "The database is unavailable.",
                Map.of(),
                request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(
            Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception", ex);
        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "An unexpected error occurred.",
                Map.of(),
                request);
    }

    private ResponseEntity<Map<String, Object>> build(
            HttpStatus status,
            String code,
            String message,
            Map<String, Object> details,
            HttpServletRequest request) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        error.put("request_id", RequestIdFilter.currentRequestId(request));
        if (details != null && !details.isEmpty()) {
            error.put("details", details);
        }
        return ResponseEntity.status(status).body(Map.of("error", error));
    }
}
