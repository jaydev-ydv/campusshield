package edu.campusshield.controller;

import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.entity.CaseStatusHistoryEntity;
import edu.campusshield.domain.entity.EmergencyDispatchEntity;
import edu.campusshield.domain.entity.NotificationEntity;
import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.entity.ReportLocationDetailEntity;
import edu.campusshield.domain.enums.CoordinateStatus;
import edu.campusshield.domain.enums.LocationSignalSource;
import edu.campusshield.domain.enums.SubmissionMode;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.service.CaseService;
import edu.campusshield.service.HealthService;
import edu.campusshield.service.IncidentService;
import edu.campusshield.service.NotificationService;
import edu.campusshield.service.ReportService;
import edu.campusshield.service.TriageService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Explicit JSON response builders matching Flask's responses.py and frontend/src/lib/api.ts.
 * No JPA entity is ever serialized directly.
 */
public final class ResponseSerializer {

    private ResponseSerializer() {}

    private static Double dec(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }

    private static String iso(OffsetDateTime value) {
        return value != null ? value.toString() : null;
    }

    public static Map<String, Object> principal(AppPrincipal p, Boolean created) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("user_id", p.userId().toString());
        body.put("email", p.email());
        body.put("role", p.role().pgValue());
        body.put("is_active", p.isActive());
        body.put("display_name", p.displayName());
        if (created != null) {
            body.put("created", created);
        }
        return body;
    }

    public static Map<String, Object> location(CampusLocationEntity loc) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("location_id", loc.getLocationId());
        body.put("code", loc.getCode());
        body.put("name", loc.getName());
        body.put("location_type", loc.getLocationType());
        if (loc.getZone() != null) {
            Map<String, Object> zone = new LinkedHashMap<>();
            zone.put("zone_id", loc.getZone().getZoneId());
            zone.put("code", loc.getZone().getCode());
            zone.put("name", loc.getZone().getName());
            body.put("zone", zone);
        } else {
            body.put("zone", null);
        }
        body.put("latitude", dec(loc.getLatitude()));
        body.put("longitude", dec(loc.getLongitude()));
        body.put("coordinate_status", loc.getCoordinateStatus().pgValue());
        body.put("is_indoor", loc.getIsIndoor());
        body.put("dispatch_note", loc.getDispatchNote());
        body.put("is_synthetic", loc.isSynthetic());
        return body;
    }

    public static Map<String, Object> category(ReportCategoryEntity c) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("category_id", c.getCategoryId());
        body.put("code", c.getCode());
        body.put("label", c.getLabel());
        body.put("kind", c.getKind().pgValue());
        body.put("emergency_eligible", c.isEmergencyEligible());
        body.put("requires_confidentiality", c.isRequiresConfidentiality());
        return body;
    }

    private static Map<String, Object> categoryRef(ReportCategoryEntity c) {
        if (c == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("category_id", c.getCategoryId());
        map.put("code", c.getCode());
        map.put("label", c.getLabel());
        return map;
    }

    public static Map<String, Object> reportSummary(ReportEntity r) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("public_ref", r.getPublicRef());
        body.put("report_kind", r.getReportKind().pgValue());
        body.put("submission_mode", r.getSubmissionMode().pgValue());
        body.put("reporter_relationship", r.getReporterRelationship().pgValue());
        body.put("category", categoryRef(r.getCategory()));
        Map<String, Object> loc = new LinkedHashMap<>();
        loc.put("location_id", r.getLocation().getLocationId());
        loc.put("code", r.getLocation().getCode());
        loc.put("name", r.getLocation().getName());
        body.put("location", loc);
        body.put("location_hint", r.getLocationHint());
        body.put("occurred_at", iso(r.getOccurredAt()));
        body.put("submitted_at", iso(r.getSubmittedAt()));
        body.put("is_emergency", r.isEmergency());
        body.put("is_ongoing", r.isOngoing());
        body.put("reporter_contactable", r.isReporterContactable());
        body.put("status", r.getCurrentStatus().pgValue());
        return body;
    }

    public static Map<String, Object> reportDetail(ReportService.ReportDetail detail) {
        Map<String, Object> body = reportSummary(detail.report());
        body.put("narrative", detail.narrative());
        body.put("narrative_available", detail.narrativeAvailable());
        if (detail.narrativeWithheldReason() != null) {
            body.put("narrative_withheld_reason", detail.narrativeWithheldReason());
        }
        body.put("evidence_count", detail.evidenceCount());
        body.put("status_history", detail.statusHistory().stream()
                .map(row -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("status", row.getToStatus().pgValue());
                    item.put("changed_at", iso(row.getChangedAt()));
                    item.put("remark", row.getRemark());
                    item.put("resolution_reason",
                            row.getResolutionReason() != null ? row.getResolutionReason().pgValue() : null);
                    return item;
                })
                .toList());
        return body;
    }

    public static Map<String, Object> submissionResult(ReportService.SubmissionResult result) {
        Map<String, Object> body = reportSummary(result.report());
        if (result.accessToken() != null) {
            body.put("access_token", result.accessToken());
            body.put("access_token_notice",
                    "Save this code now. It is the only way to check this report's status, "
                            + "it is shown once, and it cannot be recovered — the report is not linked "
                            + "to your account. You will not receive notifications about it.");
        }
        if (result.locationStatus() != null) {
            body.put("location_status", result.locationStatus());
        }
        ReportLocationDetailEntity ld = result.locationDetail();
        if (ld != null && ld.getSignalLatitude() != null) {
            Map<String, Object> coords = new LinkedHashMap<>();
            coords.put("latitude", dec(ld.getSignalLatitude()));
            coords.put("longitude", dec(ld.getSignalLongitude()));
            coords.put("accuracy_m", dec(ld.getSignalAccuracyM()));
            coords.put("captured_at", iso(ld.getSignalCapturedAt()));
            coords.put("source", ld.getSource().pgValue());
            body.put("coordinates", coords);
        }
        return body;
    }

    public static Map<String, Object> paginated(
            List<Map<String, Object>> items, long total, int limit, int offset) {
        Map<String, Object> pagination = new LinkedHashMap<>();
        pagination.put("total", total);
        pagination.put("limit", limit);
        pagination.put("offset", offset);
        pagination.put("returned", items.size());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", items);
        body.put("pagination", pagination);
        return body;
    }

    public static Map<String, Object> databaseHealth(HealthService.DatabaseHealth health) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("connected", health.connected());
        body.put("ready", health.ready());
        if (health.connected()) {
            body.put("server_version", health.serverVersion());
            body.put("migration_revision", health.migrationRevision());
            body.put("schemas_present", health.schemasPresent());
            if (!health.schemasMissing().isEmpty()) {
                body.put("schemas_missing", health.schemasMissing());
            }
        }
        if (health.error() != null) {
            body.put("error", health.error());
        }
        return body;
    }

    public static Map<String, Object> locationSignal(ReportLocationDetailEntity detail) {
        if (detail == null) {
            return null;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resolution", detail.getResolution().pgValue());
        data.put("source", detail.getSource().pgValue());
        data.put("distance_m", detail.getDistanceM());
        data.put("signal_captured_at", iso(detail.getSignalCapturedAt()));
        data.put("note", detail.getConflictNote());
        if (detail.getSource() == LocationSignalSource.DEVICE_GPS) {
            if (detail.getSignalLatitude() != null && detail.getSignalLongitude() != null) {
                data.put("signal_latitude", dec(detail.getSignalLatitude()));
                data.put("signal_longitude", dec(detail.getSignalLongitude()));
            }
            if (detail.getSignalAccuracyM() != null) {
                data.put("accuracy_m", dec(detail.getSignalAccuracyM()));
            }
        }
        return data;
    }

    public static Map<String, Object> dispatch(EmergencyDispatchEntity d) {
        if (d == null) {
            return null;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("dispatch_id", d.getDispatchId().toString());
        body.put("state", d.getState().pgValue());
        body.put("raised_at", iso(d.getRaisedAt()));
        body.put("acknowledged_at", iso(d.getAcknowledgedAt()));
        body.put("dispatched_at", iso(d.getDispatchedAt()));
        body.put("on_scene_at", iso(d.getOnSceneAt()));
        body.put("closed_at", iso(d.getClosedAt()));
        body.put("responder_note", d.getResponderNote());
        return body;
    }

    public static Map<String, Object> caseStatusEntry(CaseStatusHistoryEntity entry) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("history_id", entry.getHistoryId());
        body.put("from_status", entry.getFromStatus() != null ? entry.getFromStatus().pgValue() : null);
        body.put("to_status", entry.getToStatus().pgValue());
        body.put("changed_at", iso(entry.getChangedAt()));
        body.put("remark", entry.getRemark());
        body.put("visible_to_reporter", entry.isVisibleToReporter());
        body.put("resolution_reason",
                entry.getResolutionReason() != null ? entry.getResolutionReason().pgValue() : null);
        return body;
    }

    public static Map<String, Object> assignment(CaseService.AssignmentView view) {
        if (view == null) {
            return null;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("assignment_id", view.assignment().getAssignmentId());
        body.put("assigned_at", iso(view.assignment().getAssignedAt()));
        body.put("assignee", Map.of(
                "role", view.assignee().role().pgValue(),
                "label", view.assignee().label()));
        body.put("assigned_by", view.assignedBy() != null
                ? Map.of("role", view.assignedBy().role().pgValue(), "label", view.assignedBy().label())
                : null);
        body.put("note", view.assignment().getAssignmentNote());
        return body;
    }

    public static Map<String, Object> incidentSummary(IncidentService.IncidentRow row) {
        ReportEntity report = row.report();
        CampusLocationEntity loc = row.location();
        boolean verifiedMapped = loc.getCoordinateStatus() == CoordinateStatus.VERIFIED
                && loc.getLatitude() != null
                && loc.getLongitude() != null;

        Map<String, Object> locMap = new LinkedHashMap<>();
        locMap.put("location_id", loc.getLocationId());
        locMap.put("code", loc.getCode());
        locMap.put("name", loc.getName());
        locMap.put("latitude", verifiedMapped ? dec(loc.getLatitude()) : null);
        locMap.put("longitude", verifiedMapped ? dec(loc.getLongitude()) : null);
        locMap.put("is_mapped", verifiedMapped);
        locMap.put("coordinate_status", loc.getCoordinateStatus().pgValue());
        locMap.put("is_synthetic", loc.isSynthetic());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("public_ref", report.getPublicRef());
        body.put("report_kind", report.getReportKind().pgValue());
        body.put("category", categoryRef(row.category()));
        body.put("location", locMap);
        body.put("location_hint", report.getLocationHint());
        body.put("occurred_at", iso(report.getOccurredAt()));
        body.put("submitted_at", iso(report.getSubmittedAt()));
        body.put("is_emergency", report.isEmergency());
        body.put("is_ongoing", report.isOngoing());
        body.put("status", report.getCurrentStatus().pgValue());
        body.put("reporter_contactable", report.isReporterContactable());
        body.put("submission_mode", report.getSubmissionMode().pgValue());
        body.put("evidence_count", row.evidenceCount());
        body.put("location_signal", locationSignal(row.locationDetail()));
        body.put("dispatch", dispatch(row.dispatch()));
        body.put("is_assigned", row.isAssigned());
        return body;
    }

    public static Map<String, Object> destination(IncidentService.Destination dest) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("location_id", dest.locationId());
        body.put("code", dest.code());
        body.put("name", dest.name());
        body.put("latitude", dest.latitude());
        body.put("longitude", dest.longitude());
        body.put("is_mapped", dest.isMapped());
        body.put("navigable", dest.navigable());
        body.put("location_type", dest.locationType());
        body.put("is_indoor", dest.isIndoor());
        body.put("dispatch_note", dest.dispatchNote());
        body.put("zone_name", dest.zoneName());
        body.put("location_hint", dest.locationHint());
        body.put("is_synthetic", dest.isSynthetic());
        body.put("is_gps", dest.isGps());
        body.put("accuracy_m", dest.accuracyM());
        body.put("captured_at", iso(dest.capturedAt()));
        return body;
    }

    public static Map<String, Object> triage(TriageService.TriageView t) {
        if (t == null) {
            return null;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("suggested_category", categoryRef(t.suggestedCategory()));
        body.put("confidence", t.suggestedConfidence());
        body.put("agrees_with_reporter", t.agreesWithReporter());
        body.put("overridden_category", categoryRef(t.overriddenCategory()));
        body.put("model", t.modelName());
        body.put("model_trained_on_real_data", t.modelTrainedOnRealData());
        body.put("risk_score", t.riskScore());
        body.put("risk_band", t.riskBand());
        body.put("risk_factors", t.riskFactors());
        body.put("related", t.related().stream()
                .map(link -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("link_id", link.linkId());
                    item.put("public_ref", link.publicRef());
                    item.put("link_type", link.linkType().pgValue());
                    item.put("similarity", link.similarity());
                    item.put("review_state", link.reviewState());
                    item.put("occurred_at", iso(link.occurredAt()));
                    item.put("location_name", link.locationName());
                    item.put("category_label", link.categoryLabel());
                    return item;
                })
                .toList());
        return body;
    }

    public static Map<String, Object> incidentDetail(IncidentService.IncidentDetail detail) {
        Map<String, Object> body = incidentSummary(detail.row());
        body.put("destination", destination(detail.destination()));
        body.put("narrative", detail.narrative());
        body.put("narrative_available", detail.narrativeAvailable());
        if (detail.narrativeWithheldReason() != null) {
            body.put("narrative_withheld_reason", detail.narrativeWithheldReason());
        }
        body.put("evidence", detail.evidenceIds().stream()
                .map(id -> Map.of("evidence_id", id))
                .toList());
        body.put("triage", triage(detail.triage()));
        body.put("case_status_history", detail.statusHistory().stream()
                .map(ResponseSerializer::caseStatusEntry)
                .toList());
        body.put("assignment", assignment(detail.assignment()));

        ReportEntity report = detail.row().report();
        String guidance;
        if (report.getSubmissionMode() == SubmissionMode.ANONYMOUS) {
            guidance = "This report was submitted anonymously. There is no reporter to contact, "
                    + "and no identity is held in this system. Go to the location; do not attempt "
                    + "to work out who reported it.";
        } else if (report.isReporterContactable()) {
            guidance = "The reporter consented to contact about this report.";
        } else {
            guidance = "The reporter did not consent to being contacted about this report.";
        }
        body.put("reporter_contact_guidance", guidance);
        return body;
    }

    public static Map<String, Object> notification(NotificationService.NotificationView view) {
        NotificationEntity n = view.notification();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("notification_id", n.getNotificationId().toString());
        body.put("category", n.getCategory().pgValue());
        body.put("title", n.getTitle());
        body.put("body", n.getBody());
        body.put("related_public_ref", view.relatedPublicRef());
        body.put("created_at", iso(n.getCreatedAt()));
        body.put("read_at", iso(n.getReadAt()));
        return body;
    }
}
