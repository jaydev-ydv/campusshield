package edu.campusshield.service;

import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.entity.CaseStatusHistoryEntity;
import edu.campusshield.domain.entity.EmergencyDispatchEntity;
import edu.campusshield.domain.entity.EvidenceObjectEntity;
import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.entity.ReportLocationDetailEntity;
import edu.campusshield.domain.entity.ReportNarrativeEntity;
import edu.campusshield.domain.enums.CoordinateStatus;
import edu.campusshield.domain.enums.DispatchState;
import edu.campusshield.domain.enums.LocationSignalSource;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.CaseAssignmentRepository;
import edu.campusshield.repository.EmergencyDispatchRepository;
import edu.campusshield.repository.EvidenceObjectRepository;
import edu.campusshield.repository.ReportLocationDetailRepository;
import edu.campusshield.repository.ReportNarrativeRepository;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.AuthorizationPolicy;
import edu.campusshield.security.ReportAccessContext;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentService {

    private static final List<ReportStatus> CLOSED_STATUSES = List.of(
            ReportStatus.RESOLVED, ReportStatus.CLOSED_NO_ACTION, ReportStatus.WITHDRAWN, ReportStatus.DUPLICATE);

    private static final Map<DispatchState, Set<DispatchState>> DISPATCH_TRANSITIONS = Map.of(
            DispatchState.PENDING, Set.of(DispatchState.ACKNOWLEDGED, DispatchState.STOOD_DOWN),
            DispatchState.ACKNOWLEDGED, Set.of(DispatchState.DISPATCHED, DispatchState.STOOD_DOWN),
            DispatchState.DISPATCHED, Set.of(DispatchState.ON_SCENE, DispatchState.STOOD_DOWN),
            DispatchState.ON_SCENE, Set.of(DispatchState.CLOSED),
            DispatchState.STOOD_DOWN, Set.of(),
            DispatchState.CLOSED, Set.of());

    private final ReportRepository reportRepository;
    private final EmergencyDispatchRepository dispatchRepository;
    private final ReportLocationDetailRepository locationDetailRepository;
    private final EvidenceObjectRepository evidenceRepository;
    private final CaseAssignmentRepository assignmentRepository;
    private final ReportNarrativeRepository narrativeRepository;
    private final ReportService reportService;
    private final TriageService triageService;
    private final CaseService caseService;

    public IncidentService(
            ReportRepository reportRepository,
            EmergencyDispatchRepository dispatchRepository,
            ReportLocationDetailRepository locationDetailRepository,
            EvidenceObjectRepository evidenceRepository,
            CaseAssignmentRepository assignmentRepository,
            ReportNarrativeRepository narrativeRepository,
            ReportService reportService,
            TriageService triageService,
            CaseService caseService) {
        this.reportRepository = reportRepository;
        this.dispatchRepository = dispatchRepository;
        this.locationDetailRepository = locationDetailRepository;
        this.evidenceRepository = evidenceRepository;
        this.assignmentRepository = assignmentRepository;
        this.narrativeRepository = narrativeRepository;
        this.reportService = reportService;
        this.triageService = triageService;
        this.caseService = caseService;
    }

    public record IncidentRow(
            ReportEntity report,
            CampusLocationEntity location,
            ReportCategoryEntity category,
            EmergencyDispatchEntity dispatch,
            ReportLocationDetailEntity locationDetail,
            long evidenceCount,
            boolean isAssigned) {}

    public record IncidentQueue(List<IncidentRow> rows, long total, boolean mappingAvailable) {}

    public record Destination(
            int locationId,
            String code,
            String name,
            Double latitude,
            Double longitude,
            boolean isMapped,
            boolean navigable,
            String locationType,
            Boolean isIndoor,
            String dispatchNote,
            String zoneName,
            String locationHint,
            boolean isSynthetic,
            boolean isGps,
            Double accuracyM,
            OffsetDateTime capturedAt) {}

    public record IncidentDetail(
            IncidentRow row,
            Destination destination,
            String narrative,
            boolean narrativeAvailable,
            String narrativeWithheldReason,
            List<String> evidenceIds,
            TriageService.TriageView triage,
            List<CaseStatusHistoryEntity> statusHistory,
            CaseService.AssignmentView assignment) {}

    @Transactional(readOnly = true)
    public IncidentQueue queue(AppPrincipal principal, int limit, int offset, List<ReportStatus> statuses) {
        return queue(principal, limit, offset, statuses, "priority");
    }

    @Transactional(readOnly = true)
    public IncidentQueue queue(
            AppPrincipal principal, int limit, int offset, List<ReportStatus> statuses, String sort) {
        requireResponder(principal);
        boolean isAdmin = principal.role() == UserRole.ADMIN;
        boolean hasFilter = statuses != null && !statuses.isEmpty();
        List<ReportStatus> filterList = hasFilter ? statuses : List.of(ReportStatus.SUBMITTED);
        PageRequest page = PageRequest.of(offset / limit, limit);

        List<ReportEntity> reports = "recent".equalsIgnoreCase(sort)
                ? reportRepository.findVisibleIncidentsRecent(
                        principal.role(), isAdmin, CLOSED_STATUSES, hasFilter, filterList, page)
                : reportRepository.findVisibleIncidents(
                        principal.role(), isAdmin, CLOSED_STATUSES, hasFilter, filterList, page);
        long total = reports.size() < limit && offset == 0
                ? reports.size()
                : reportRepository.countVisibleIncidents(
                        principal.role(), isAdmin, CLOSED_STATUSES, hasFilter, filterList);

        List<IncidentRow> rows = rowsFor(reports);
        boolean mappingAvailable = rows.stream().anyMatch(r ->
                (r.location().getLatitude() != null
                        && r.location().getCoordinateStatus() == CoordinateStatus.VERIFIED)
                        || (r.locationDetail() != null && r.locationDetail().getSignalLatitude() != null));
        return new IncidentQueue(rows, total, mappingAvailable);
    }

    @Transactional(readOnly = true)
    public IncidentDetail detail(AppPrincipal principal, String publicRef) {
        requireResponder(principal);
        ReportEntity report = reportRepository.findByPublicRef(publicRef)
                .orElseThrow(() -> ApiExceptions.notFound("No such incident."));

        ReportAccessContext ctx = reportService.accessContext(report, false);
        if (!AuthorizationPolicy.canViewReport(principal, ctx)) {
            throw ApiExceptions.notFound("No such incident.");
        }

        IncidentRow row = rowFor(report);
        boolean mayReadNarrative = AuthorizationPolicy.canViewNarrative(principal, ctx);
        String narrativeText = null;
        String withheld = null;
        if (mayReadNarrative) {
            narrativeText = narrativeRepository.findById(report.getReportId())
                    .map(ReportNarrativeEntity::getNarrative)
                    .orElse(null);
        } else {
            withheld = ctx.requiresConfidentiality()
                    ? "This category is handled confidentially by the ICC."
                    : "Your role has access to incident details but not to the reporter's account.";
        }

        List<String> evidenceIds = evidenceRepository
                .findByReportIdAndIsPurgedFalseOrderByUploadedAtAsc(report.getReportId())
                .stream()
                .map(EvidenceObjectEntity::getEvidenceId)
                .map(UUID::toString)
                .toList();

        Set<UUID> visible = visibleReportIds(principal);
        TriageService.TriageView triage = triageService.viewFor(report, visible);
        List<CaseStatusHistoryEntity> history = caseService.fullHistory(report.getReportId());
        CaseService.AssignmentView assignment = caseService.currentAssignment(report.getReportId());

        return new IncidentDetail(
                row,
                destinationFor(row.location(), report.getLocationHint(), row.locationDetail()),
                narrativeText,
                mayReadNarrative,
                withheld,
                evidenceIds,
                triage,
                history,
                assignment);
    }

    @Transactional
    public EmergencyDispatchEntity raiseDispatch(AppPrincipal principal, String publicRef) {
        ReportEntity report = authorisedOperationalReport(principal, publicRef);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        if (!report.isEmergency()) {
            throw ApiExceptions.conflict(
                    "Only an emergency report can be dispatched.",
                    Map.of("public_ref", report.getPublicRef(), "is_emergency", false));
        }

        EmergencyDispatchEntity existing = dispatchRepository
                .findTopByReportIdOrderByRaisedAtDesc(report.getReportId())
                .orElse(null);
        if (existing != null && !existing.getState().isTerminal()) {
            throw ApiExceptions.conflict(
                    "A dispatch is already open for this incident.",
                    Map.of("state", existing.getState().pgValue()));
        }

        EmergencyDispatchEntity dispatch = new EmergencyDispatchEntity();
        dispatch.setReportId(report.getReportId());
        dispatch.setState(DispatchState.PENDING);
        dispatch.setRaisedAt(now);
        return dispatchRepository.saveAndFlush(dispatch);
    }

    @Transactional
    public EmergencyDispatchEntity advanceDispatch(
            AppPrincipal principal,
            String publicRef,
            DispatchState target,
            String note) {
        ReportEntity report = authorisedOperationalReport(principal, publicRef);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        EmergencyDispatchEntity dispatch = dispatchRepository
                .findTopByReportIdOrderByRaisedAtDesc(report.getReportId())
                .orElseThrow(() -> ApiExceptions.notFound("No dispatch has been raised for this incident."));

        Set<DispatchState> allowed = DISPATCH_TRANSITIONS.getOrDefault(dispatch.getState(), Set.of());
        if (!allowed.contains(target)) {
            throw ApiExceptions.conflict(
                    String.format("A dispatch that is %s cannot become %s.",
                            dispatch.getState().pgValue(), target.pgValue()),
                    Map.of(
                            "state", dispatch.getState().pgValue(),
                            "allowed", allowed.stream().map(DispatchState::pgValue).sorted().toList()));
        }

        dispatch.setState(target);
        switch (target) {
            case ACKNOWLEDGED -> {
                dispatch.setAcknowledgedAt(now);
                dispatch.setAcknowledgedBy(principal.userId());
            }
            case DISPATCHED -> dispatch.setDispatchedAt(now);
            case ON_SCENE -> dispatch.setOnSceneAt(now);
            case CLOSED, STOOD_DOWN -> dispatch.setClosedAt(now);
            default -> {}
        }

        if (note != null && !note.isBlank()) {
            dispatch.setResponderNote(note);
        }
        return dispatchRepository.saveAndFlush(dispatch);
    }

    @Transactional
    public void overrideCategory(AppPrincipal principal, String publicRef, int categoryId) {
        ReportEntity report = authorisedOperationalReport(principal, publicRef);
        triageService.overrideCategory(report, categoryId, principal.userId());
    }

    @Transactional
    public void reviewLink(AppPrincipal principal, String publicRef, long linkId, boolean confirmed) {
        ReportEntity report = authorisedOperationalReport(principal, publicRef);
        triageService.reviewLink(report, linkId, confirmed, principal.userId(), visibleReportIds(principal));
    }

    private ReportEntity authorisedOperationalReport(AppPrincipal principal, String publicRef) {
        requireResponder(principal);
        ReportEntity report = reportRepository.findByPublicRef(publicRef)
                .orElseThrow(() -> ApiExceptions.notFound("No such incident."));
        ReportAccessContext ctx = reportService.accessContext(report, false);
        if (!AuthorizationPolicy.canManageCase(principal, ctx)) {
            throw ApiExceptions.notFound("No such incident.");
        }
        return report;
    }

    private void requireResponder(AppPrincipal principal) {
        if (principal == null || !principal.isActive() || principal.role() == UserRole.STUDENT) {
            throw ApiExceptions.forbidden("This account cannot view the responder map.");
        }
    }

    private Set<UUID> visibleReportIds(AppPrincipal principal) {
        boolean isAdmin = principal.role() == UserRole.ADMIN;
        return new HashSet<>(reportRepository.findVisibleIncidentIds(
                principal.role(),
                isAdmin,
                CLOSED_STATUSES,
                false,
                List.of(ReportStatus.SUBMITTED),
                PageRequest.of(0, 500)));
    }

    private List<IncidentRow> rowsFor(List<ReportEntity> reports) {
        if (reports.isEmpty()) {
            return List.of();
        }
        List<UUID> reportIds = reports.stream().map(ReportEntity::getReportId).toList();

        Map<UUID, EmergencyDispatchEntity> dispatches = new HashMap<>();
        for (EmergencyDispatchEntity dispatch : dispatchRepository.findByReportIdInOrderByRaisedAtDesc(reportIds)) {
            dispatches.putIfAbsent(dispatch.getReportId(), dispatch);
        }

        Map<UUID, ReportLocationDetailEntity> locationDetails = locationDetailRepository.findAllById(reportIds)
                .stream()
                .collect(Collectors.toMap(ReportLocationDetailEntity::getReportId, Function.identity()));

        Map<UUID, Long> evidenceCounts = new HashMap<>();
        for (Object[] row : evidenceRepository.countActiveByReportIds(reportIds)) {
            evidenceCounts.put((UUID) row[0], ((Number) row[1]).longValue());
        }

        Set<UUID> assignedIds = new HashSet<>(assignmentRepository.findAssignedReportIds(reportIds));

        return reports.stream()
                .map(report -> new IncidentRow(
                        report,
                        report.getLocation(),
                        report.getCategory(),
                        dispatches.get(report.getReportId()),
                        locationDetails.get(report.getReportId()),
                        evidenceCounts.getOrDefault(report.getReportId(), 0L),
                        assignedIds.contains(report.getReportId())))
                .toList();
    }

    private IncidentRow rowFor(ReportEntity report) {
        return new IncidentRow(
                report,
                report.getLocation(),
                report.getCategory(),
                dispatchRepository.findTopByReportIdOrderByRaisedAtDesc(report.getReportId()).orElse(null),
                locationDetailRepository.findById(report.getReportId()).orElse(null),
                evidenceRepository.countByReportIdAndIsPurgedFalse(report.getReportId()),
                assignmentRepository.existsByReportIdAndIsActiveTrue(report.getReportId()));
    }

    public static Destination destinationFor(
            CampusLocationEntity location,
            String locationHint,
            ReportLocationDetailEntity locationDetail) {
        if (locationDetail != null
                && locationDetail.getSource() == LocationSignalSource.DEVICE_GPS
                && locationDetail.getSignalLatitude() != null
                && locationDetail.getSignalLongitude() != null) {
            double lat = locationDetail.getSignalLatitude().doubleValue();
            double lon = locationDetail.getSignalLongitude().doubleValue();
            Double acc = locationDetail.getSignalAccuracyM() != null
                    ? locationDetail.getSignalAccuracyM().doubleValue()
                    : null;
            String name = ReportService.EMERGENCY_SENTINEL_LOCATION_CODE.equals(location.getCode())
                    ? "Reporter Device GPS Position"
                    : location.getName() + " (Device GPS)";
            return new Destination(
                    location.getLocationId(),
                    location.getCode(),
                    name,
                    lat,
                    lon,
                    true,
                    true,
                    "device_gps",
                    location.getIsIndoor(),
                    location.getDispatchNote(),
                    location.getZone() != null ? location.getZone().getName() : null,
                    locationHint,
                    false,
                    true,
                    acc,
                    locationDetail.getSignalCapturedAt());
        }

        boolean mapped = location.getCoordinateStatus() == CoordinateStatus.VERIFIED
                && location.getLatitude() != null
                && location.getLongitude() != null;
        Double lat = mapped ? location.getLatitude().doubleValue() : null;
        Double lon = mapped ? location.getLongitude().doubleValue() : null;
        return new Destination(
                location.getLocationId(),
                location.getCode(),
                location.getName(),
                lat,
                lon,
                mapped,
                lat != null && lon != null,
                location.getLocationType(),
                location.getIsIndoor(),
                location.getDispatchNote(),
                location.getZone() != null ? location.getZone().getName() : null,
                locationHint,
                location.isSynthetic(),
                false,
                null,
                null);
    }
}
