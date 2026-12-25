package edu.campusshield.controller;

import edu.campusshield.domain.entity.CaseStatusHistoryEntity;
import edu.campusshield.domain.entity.EmergencyDispatchEntity;
import edu.campusshield.domain.enums.DispatchState;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.ResolutionReason;
import edu.campusshield.exception.ApiException;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.RequestIdFilter;
import edu.campusshield.service.AuditService;
import edu.campusshield.service.CaseService;
import edu.campusshield.service.IncidentService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private static final int MAX_PAGE = 200;

    private final IncidentService incidentService;
    private final CaseService caseService;
    private final AuditService auditService;

    public IncidentController(
            IncidentService incidentService,
            CaseService caseService,
            AuditService auditService) {
        this.incidentService = incidentService;
        this.caseService = caseService;
        this.auditService = auditService;
    }

    @GetMapping
    public Map<String, Object> listIncidents(
            Authentication authentication,
            @RequestParam(name = "limit", defaultValue = "100") int limit,
            @RequestParam(name = "offset", defaultValue = "0") int offset,
            @RequestParam(name = "status", required = false) String statusParam,
            @RequestParam(name = "sort", defaultValue = "priority") String sortParam,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        int boundedLimit = Math.max(1, Math.min(MAX_PAGE, limit));
        int boundedOffset = Math.max(0, offset);
        List<ReportStatus> statuses = parseStatusFilter(statusParam);
        String normalizedSort = normalizeSort(sortParam);

        IncidentService.IncidentQueue queue = audited(
                "incident.queue_view",
                "queue",
                principal,
                request,
                () -> incidentService.queue(principal, boundedLimit, boundedOffset, statuses, normalizedSort));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("returned", queue.rows().size());
        detail.put("status_filter", statuses != null ? statuses.stream().map(ReportStatus::pgValue).toList() : null);
        auditService.recordSuccess(
                "incident.queue_view",
                "incident",
                "queue",
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                detail);

        var items = queue.rows().stream().map(ResponseSerializer::incidentSummary).toList();
        Map<String, Object> body = ResponseSerializer.paginated(items, queue.total(), boundedLimit, boundedOffset);
        body.put("mapping_available", queue.mappingAvailable());
        return body;
    }

    @GetMapping("/{public_ref}")
    public Map<String, Object> getIncident(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);

        IncidentService.IncidentDetail detail = audited(
                "incident.view",
                publicRef,
                principal,
                request,
                () -> incidentService.detail(principal, publicRef));

        auditService.recordSuccess(
                "incident.view",
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of(
                        "narrative_read", detail.narrativeAvailable(),
                        "evidence_count", detail.evidenceIds().size()));

        return ResponseSerializer.incidentDetail(detail);
    }

    @PostMapping("/{public_ref}/dispatch")
    public ResponseEntity<Map<String, Object>> raiseDispatch(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);

        EmergencyDispatchEntity dispatch = audited(
                "dispatch.raised",
                publicRef,
                principal,
                request,
                () -> incidentService.raiseDispatch(principal, publicRef));

        auditService.recordSuccess(
                "dispatch.raised",
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of("state", dispatch.getState().pgValue()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseSerializer.dispatch(dispatch));
    }

    @PostMapping("/{public_ref}/dispatch/state")
    public Map<String, Object> advanceDispatch(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        if (body == null || !body.containsKey("state")) {
            throw ApiExceptions.malformed("Send a JSON body with a 'state' field.");
        }
        DispatchState target;
        try {
            target = DispatchState.fromValue(String.valueOf(body.get("state")));
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.validationField(
                    "Unknown dispatch state.", "state", "Invalid dispatch state.");
        }
        Object rawNote = body.get("note");
        if (rawNote != null && !(rawNote instanceof String)) {
            throw ApiExceptions.malformed("'note' must be a string.");
        }
        String note = rawNote instanceof String s && !s.isBlank() ? s : null;

        String action = "dispatch." + target.pgValue();
        EmergencyDispatchEntity dispatch = audited(
                action,
                publicRef,
                principal,
                request,
                () -> incidentService.advanceDispatch(principal, publicRef, target, note));

        auditService.recordSuccess(
                action,
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of("state", dispatch.getState().pgValue()));

        return ResponseSerializer.dispatch(dispatch);
    }

    @PostMapping("/{public_ref}/category")
    public ResponseEntity<Void> overrideCategory(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        if (body == null || !(body.get("category_id") instanceof Number num)) {
            throw ApiExceptions.malformed("Send a JSON body with an integer 'category_id'.");
        }
        int categoryId = num.intValue();

        audited("triage.category_override", publicRef, principal, request, () -> {
            incidentService.overrideCategory(principal, publicRef, categoryId);
            return null;
        });

        auditService.recordSuccess(
                "triage.category_override",
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of("category_id", categoryId));

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{public_ref}/links/{link_id}")
    public ResponseEntity<Void> reviewLink(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @PathVariable("link_id") long linkId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        if (body == null || !(body.get("confirmed") instanceof Boolean confirmed)) {
            throw ApiExceptions.malformed("Send a JSON body with a boolean 'confirmed'.");
        }

        String action = confirmed ? "triage.link_confirmed" : "triage.link_rejected";
        audited(action, publicRef, principal, request, () -> {
            incidentService.reviewLink(principal, publicRef, linkId, confirmed);
            return null;
        });

        auditService.recordSuccess(
                action,
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of("link_id", linkId));

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{public_ref}/status")
    public ResponseEntity<Map<String, Object>> changeCaseStatus(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        if (body == null || !body.containsKey("target")) {
            throw ApiExceptions.malformed("Send a JSON body with a 'target' field.");
        }

        ReportStatus target;
        try {
            target = ReportStatus.fromValue(String.valueOf(body.get("target")));
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.validationField("Unknown case status.", "status", "Invalid status.");
        }

        Object rawRemark = body.get("remark");
        if (rawRemark != null && !(rawRemark instanceof String)) {
            throw ApiExceptions.malformed("'remark' must be a string.");
        }
        String remark = (String) rawRemark;

        Object rawReason = body.get("resolution_reason");
        if (rawReason != null && !(rawReason instanceof String)) {
            throw ApiExceptions.malformed("'resolution_reason' must be a string.");
        }
        ResolutionReason reason = null;
        if (rawReason instanceof String str && !str.isBlank()) {
            try {
                reason = ResolutionReason.fromValue(str);
            } catch (IllegalArgumentException ex) {
                throw ApiExceptions.validationField(
                        "Unknown resolution reason.", "resolution_reason", "Invalid resolution_reason.");
            }
        }

        Object rawVisible = body.get("visible_to_reporter");
        boolean visible = true;
        if (rawVisible != null) {
            if (!(rawVisible instanceof Boolean b)) {
                throw ApiExceptions.malformed("'visible_to_reporter' must be a boolean.");
            }
            visible = b;
        }

        final ResolutionReason finalReason = reason;
        final boolean finalVisible = visible;
        CaseStatusHistoryEntity entry = audited(
                "case.status_change",
                publicRef,
                principal,
                request,
                () -> caseService.changeStatus(
                        principal, publicRef, target, remark, finalReason, finalVisible));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("from_status", entry.getFromStatus() != null ? entry.getFromStatus().pgValue() : null);
        detail.put("to_status", entry.getToStatus().pgValue());
        detail.put("resolution_reason", entry.getResolutionReason() != null ? entry.getResolutionReason().pgValue() : null);
        auditService.recordSuccess(
                "case.status_change",
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                detail);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseSerializer.caseStatusEntry(entry));
    }

    @PostMapping("/{public_ref}/assign")
    public ResponseEntity<Map<String, Object>> assignCase(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        Map<String, Object> payload = body != null ? body : Map.of();

        UUID assigneeId = null;
        Object rawAssignee = payload.get("assignee_user_id");
        if (rawAssignee != null) {
            if (!(rawAssignee instanceof String s)) {
                throw ApiExceptions.malformed("'assignee_user_id' must be a string.");
            }
            if (!s.isBlank()) {
                try {
                    assigneeId = UUID.fromString(s);
                } catch (IllegalArgumentException ex) {
                    throw ApiExceptions.malformed("'assignee_user_id' must be a UUID.");
                }
            }
        }

        Object rawNote = payload.get("note");
        if (rawNote != null && !(rawNote instanceof String)) {
            throw ApiExceptions.malformed("'note' must be a string.");
        }
        String note = (String) rawNote;

        final UUID finalAssigneeId = assigneeId;
        CaseService.AssignmentView view = audited(
                "case.assign",
                publicRef,
                principal,
                request,
                () -> caseService.assign(principal, publicRef, finalAssigneeId, note));

        auditService.recordSuccess(
                "case.assign",
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                Map.of(
                        "assignee_role", view.assignee().role().pgValue(),
                        "self_assigned", finalAssigneeId == null));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseSerializer.assignment(view));
    }

    @PostMapping("/{public_ref}/unassign")
    public ResponseEntity<Void> unassignCase(
            Authentication authentication,
            @PathVariable("public_ref") String publicRef,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        Object rawNote = body != null ? body.get("note") : null;
        if (rawNote != null && !(rawNote instanceof String)) {
            throw ApiExceptions.malformed("'note' must be a string.");
        }
        String note = (String) rawNote;

        audited("case.unassign", publicRef, principal, request, () -> {
            caseService.unassign(principal, publicRef, note);
            return null;
        });

        auditService.recordSuccess(
                "case.unassign",
                "incident",
                publicRef,
                principal,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                null);

        return ResponseEntity.noContent().build();
    }

    private List<ReportStatus> parseStatusFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        List<ReportStatus> result = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                try {
                    result.add(ReportStatus.fromValue(trimmed));
                } catch (IllegalArgumentException ex) {
                    throw ApiExceptions.malformed("status must be a comma-separated list of valid report statuses.");
                }
            }
        }
        return result.isEmpty() ? null : result;
    }

    private String normalizeSort(String raw) {
        if (raw == null || raw.isBlank() || "priority".equalsIgnoreCase(raw.trim())) {
            return "priority";
        }
        if ("recent".equalsIgnoreCase(raw.trim())) {
            return "recent";
        }
        throw ApiExceptions.malformed("sort must be 'priority' or 'recent'.");
    }

    private <T> T audited(
            String action,
            String objectId,
            AppPrincipal principal,
            HttpServletRequest request,
            Supplier<T> work) {
        try {
            return work.get();
        } catch (ApiException ex) {
            int code = ex.getStatus().value();
            if (code == 401 || code == 403 || code == 404 || code == 409) {
                auditService.recordDenied(
                        action,
                        "incident",
                        objectId,
                        principal,
                        RequestIdFilter.currentRequestId(request),
                        Map.of("reason", ex.getCode()));
            }
            throw ex;
        }
    }
}
