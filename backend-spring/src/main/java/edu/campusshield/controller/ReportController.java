package edu.campusshield.controller;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.EvidenceObjectEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.enums.ReporterRelationship;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.RequestIdFilter;
import edu.campusshield.service.AuditService;
import edu.campusshield.service.EvidenceService;
import edu.campusshield.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private static final Pattern HEX_32 = Pattern.compile("^[a-f0-9]{32}$");

    private static final Map<String, String> FORBIDDEN_CREATE_FIELDS = Map.ofEntries(
            Map.entry("user_id", "The reporter is taken from your authenticated session, never the request body."),
            Map.entry("reporter_user_id", "The reporter is taken from your authenticated session."),
            Map.entry("submission_mode", "Use `anonymous` instead; submission_mode is immutable once set."),
            Map.entry("reporter_contactable", "Derived from your consent, not settable directly."),
            Map.entry("public_ref", "Assigned by the server."),
            Map.entry("report_id", "Assigned by the server."),
            Map.entry("current_status", "Set by authorities through the case workflow."),
            Map.entry("current_risk_score", "Computed by the system."),
            Map.entry("current_risk_band", "Computed by the system."),
            Map.entry("storage_path", "Storage paths are assigned by the server, never by the client."),
            Map.entry("evidence", "Send `evidence_tokens` from POST /evidence instead of file metadata."),
            Map.entry("latitude", "The location comes from location_id, never a client-supplied coordinate."),
            Map.entry("longitude", "The location comes from location_id, never a client-supplied coordinate."));

    private static final Set<String> ALLOWED_CREATE_FIELDS = Set.of(
            "category_id", "location_id", "occurred_at", "narrative", "anonymous",
            "reporter_relationship", "location_hint", "is_emergency", "is_ongoing",
            "contact_consent", "evidence_tokens");

    private static final Set<String> ALLOWED_SOS_FIELDS = Set.of(
            "latitude", "longitude", "accuracy", "captured_at", "reporter_relationship");

    private final ReportService reportService;
    private final EvidenceService evidenceService;
    private final AuditService auditService;
    private final CampusShieldProperties properties;

    public ReportController(
            ReportService reportService,
            EvidenceService evidenceService,
            AuditService auditService,
            CampusShieldProperties properties) {
        this.reportService = reportService;
        this.evidenceService = evidenceService;
        this.auditService = auditService;
        this.properties = properties;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createReport(
            Authentication authentication,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        if (body == null) {
            throw ApiExceptions.malformed("Request body must be a JSON object.");
        }

        Map<String, List<String>> forbidden = new LinkedHashMap<>();
        for (var entry : FORBIDDEN_CREATE_FIELDS.entrySet()) {
            if (body.containsKey(entry.getKey())) {
                forbidden.put(entry.getKey(), List.of(entry.getValue()));
            }
        }
        if (!forbidden.isEmpty()) {
            throw ApiExceptions.validationFields("The request body failed validation.", forbidden);
        }
        for (String key : body.keySet()) {
            if (!ALLOWED_CREATE_FIELDS.contains(key)) {
                throw ApiExceptions.validationField("The request body failed validation.", key, "Unknown field.");
            }
        }

        short categoryId = parseSmallInt(body.get("category_id"), "category_id");
        int locationId = parsePositiveInt(body.get("location_id"), "location_id");
        OffsetDateTime occurredAt = parseIsoDateTime(body.get("occurred_at"), "occurred_at", true);
        String narrative = parseNarrative(body.get("narrative"));
        boolean anonymous = parseBoolean(body.get("anonymous"), false, "anonymous");
        ReporterRelationship rel = parseRelationship(body.get("reporter_relationship"));
        String locationHint = parseLocationHint(body.get("location_hint"));
        boolean isEmergency = parseBoolean(body.get("is_emergency"), false, "is_emergency");
        boolean isOngoing = parseBoolean(body.get("is_ongoing"), false, "is_ongoing");
        boolean contactConsent = parseBoolean(body.get("contact_consent"), true, "contact_consent");
        List<String> evidenceTokens = parseEvidenceTokens(body.get("evidence_tokens"), false);

        ReportService.ReportSubmission submission = new ReportService.ReportSubmission(
                categoryId,
                locationId,
                occurredAt,
                narrative,
                anonymous,
                rel,
                locationHint,
                isEmergency,
                isOngoing,
                contactConsent,
                evidenceTokens,
                null);

        ReportService.SubmissionResult result = reportService.submit(principal, submission);

        auditService.recordSuccess(
                "report.create",
                "report",
                result.report().getPublicRef(),
                principal,
                RequestIdFilter.currentRequestId(request),
                request.getRemoteAddr(),
                request.getHeader("User-Agent"),
                Map.of(
                        "submission_mode", result.report().getSubmissionMode().pgValue(),
                        "is_emergency", result.report().isEmergency()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseSerializer.submissionResult(result));
    }

    @PostMapping("/emergency")
    public ResponseEntity<Map<String, Object>> triggerEmergency(
            Authentication authentication,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        Map<String, Object> payload = body != null ? body : Map.of();

        for (String key : payload.keySet()) {
            if (!ALLOWED_SOS_FIELDS.contains(key)) {
                throw ApiExceptions.validationField("The request body failed validation.", key, "Unknown field.");
            }
        }

        Double lat = parseDoubleOpt(payload.get("latitude"), "latitude", -90.0, 90.0);
        Double lon = parseDoubleOpt(payload.get("longitude"), "longitude", -180.0, 180.0);
        if ((lat == null) != (lon == null)) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    lat != null ? "longitude" : "latitude",
                    "latitude and longitude must both be present or both be omitted.");
        }

        Double accuracy = parseDoubleOpt(payload.get("accuracy"), "accuracy", 0.0, Double.MAX_VALUE);
        if (lat == null) {
            accuracy = null;
        }

        OffsetDateTime capturedAt = parseIsoDateTime(payload.get("captured_at"), "captured_at", false);
        if (capturedAt != null) {
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            if (Duration.between(now, capturedAt).getSeconds() > 120) {
                throw ApiExceptions.validationField(
                        "The request body failed validation.",
                        "captured_at",
                        "Location timestamp cannot be in the future.");
            }
            if (Duration.between(capturedAt, now).toDays() > 7) {
                throw ApiExceptions.validationField(
                        "The request body failed validation.",
                        "captured_at",
                        "Location timestamp is too old.");
            }
        }

        ReporterRelationship rel = parseRelationship(payload.get("reporter_relationship"));

        ReportService.SubmissionResult result = reportService.submitSos(
                principal, lat, lon, accuracy, capturedAt, rel);

        auditService.recordSuccess(
                "report.emergency",
                "report",
                result.report().getPublicRef(),
                principal,
                RequestIdFilter.currentRequestId(request),
                request.getRemoteAddr(),
                request.getHeader("User-Agent"),
                Map.of("has_location", lat != null));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseSerializer.submissionResult(result));
    }

    @GetMapping("/mine")
    public Map<String, Object> listMyReports(
            Authentication authentication,
            @RequestParam(name = "limit", defaultValue = "50") int limit,
            @RequestParam(name = "offset", defaultValue = "0") int offset) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        int boundedLimit = Math.max(1, Math.min(100, limit));
        int boundedOffset = Math.max(0, offset);

        ReportService.ReportsPage page = reportService.listOwnReports(
                principal, boundedLimit, boundedOffset);
        var items = page.items().stream().map(ResponseSerializer::reportSummary).toList();
        return ResponseSerializer.paginated(items, page.total(), boundedLimit, boundedOffset);
    }

    @GetMapping("/{public_ref}")
    public Map<String, Object> getReport(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestHeader(name = "X-Report-Token", required = false) String reportToken,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.optionalAppPrincipal(authentication);
        ReportService.ReportDetail detail = reportService.getReportDetail(
                principal, publicRef, reportToken);

        auditService.recordSuccess(
                "report.view",
                "report",
                detail.report().getPublicRef(),
                principal,
                RequestIdFilter.currentRequestId(request),
                request.getRemoteAddr(),
                request.getHeader("User-Agent"),
                Map.of(
                        "via_token", reportToken != null && !reportToken.isBlank(),
                        "narrative_disclosed", detail.narrativeAvailable()));

        return ResponseSerializer.reportDetail(detail);
    }

    @PostMapping("/{public_ref}/evidence")
    public ResponseEntity<Map<String, Object>> attachEvidence(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        if (body == null || !Set.of("evidence_tokens").equals(body.keySet())) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    "evidence_tokens",
                    "Send a JSON object containing only 'evidence_tokens'.");
        }
        List<String> tokens = parseEvidenceTokens(body.get("evidence_tokens"), true);

        ReportEntity report = reportService.getReportForReporter(principal, publicRef);
        List<EvidenceObjectEntity> attached = evidenceService.attachAll(
                tokens, report.getReportId(), properties.getMaxEvidencePerReport());

        auditService.recordSuccess(
                "report.evidence_attached",
                "report",
                report.getPublicRef(),
                principal,
                RequestIdFilter.currentRequestId(request),
                request.getRemoteAddr(),
                request.getHeader("User-Agent"),
                Map.of("count", attached.size()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("evidence_ids",
                        attached.stream().map(e -> e.getEvidenceId().toString()).toList()));
    }

    private short parseSmallInt(Object raw, String field) {
        if (!(raw instanceof Number num)) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Required integer.");
        }
        long val = num.longValue();
        if (val < 1 || val > Short.MAX_VALUE) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Out of range.");
        }
        return (short) val;
    }

    private int parsePositiveInt(Object raw, String field) {
        if (!(raw instanceof Number num)) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Required integer.");
        }
        long val = num.longValue();
        if (val < 1 || val > Integer.MAX_VALUE) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Out of range.");
        }
        return (int) val;
    }

    private OffsetDateTime parseIsoDateTime(Object raw, String field, boolean required) {
        if (raw == null) {
            if (required) {
                throw ApiExceptions.validationField("The request body failed validation.", field, "Required.");
            }
            return null;
        }
        if (!(raw instanceof String str) || str.isBlank()) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Must be an ISO-8601 timestamp.");
        }
        try {
            return OffsetDateTime.parse(str.trim());
        } catch (DateTimeParseException ex) {
            try {
                return Instant.parse(str.trim()).atOffset(ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                throw ApiExceptions.validationField("The request body failed validation.", field, "Invalid ISO-8601 timestamp.");
            }
        }
    }

    private String parseNarrative(Object raw) {
        if (!(raw instanceof String str)) {
            throw ApiExceptions.validationField("The request body failed validation.", "narrative", "Required string.");
        }
        if (str.length() < 10 || str.length() > 8000) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    "narrative",
                    "Length must be between 10 and 8000 characters.");
        }
        return str;
    }

    private boolean parseBoolean(Object raw, boolean defaultVal, String field) {
        if (raw == null) {
            return defaultVal;
        }
        if (!(raw instanceof Boolean b)) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Must be a boolean.");
        }
        return b;
    }

    private ReporterRelationship parseRelationship(Object raw) {
        if (raw == null) {
            return ReporterRelationship.AFFECTED;
        }
        if (!(raw instanceof String str)) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    "reporter_relationship",
                    "Must be one of: affected, witness, third_party.");
        }
        try {
            return ReporterRelationship.fromValue(str);
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    "reporter_relationship",
                    "Must be one of: affected, witness, third_party.");
        }
    }

    private String parseLocationHint(Object raw) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof String str) || str.length() > 500) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    "location_hint",
                    "Must be at most 500 characters.");
        }
        return str;
    }

    private Double parseDoubleOpt(Object raw, String field, double min, double max) {
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Number num)) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Must be a number.");
        }
        double val = num.doubleValue();
        if (!Double.isFinite(val) || val < min || val > max) {
            throw ApiExceptions.validationField("The request body failed validation.", field, "Value out of range.");
        }
        return val;
    }

    private List<String> parseEvidenceTokens(Object raw, boolean required) {
        if (raw == null) {
            if (required) {
                throw ApiExceptions.validationField(
                        "The request body failed validation.", "evidence_tokens", "Required.");
            }
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.", "evidence_tokens", "Must be an array.");
        }
        if (required && list.isEmpty()) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.", "evidence_tokens", "At least one token is required.");
        }
        if (list.size() > properties.getMaxEvidencePerReport()) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.", "evidence_tokens", "Too many tokens.");
        }
        List<String> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof String s) || !HEX_32.matcher(s).matches()) {
                throw ApiExceptions.validationField(
                        "The request body failed validation.", "evidence_tokens", "Invalid token format.");
            }
            out.add(s);
        }
        return out;
    }
}
