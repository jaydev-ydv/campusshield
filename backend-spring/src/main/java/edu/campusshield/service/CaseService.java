package edu.campusshield.service;

import edu.campusshield.domain.entity.AppUserEntity;
import edu.campusshield.domain.entity.CaseAssignmentEntity;
import edu.campusshield.domain.entity.CaseStatusHistoryEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.ResolutionReason;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.AppUserRepository;
import edu.campusshield.repository.CaseAssignmentRepository;
import edu.campusshield.repository.CaseStatusHistoryRepository;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.AuthorizationPolicy;
import edu.campusshield.security.ReportAccessContext;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CaseService {

    public static final Set<ReportStatus> TERMINAL_STATUSES = Set.of(
            ReportStatus.RESOLVED,
            ReportStatus.CLOSED_NO_ACTION,
            ReportStatus.DUPLICATE,
            ReportStatus.WITHDRAWN);

    private static final Map<ReportStatus, Set<ReportStatus>> CASE_TRANSITIONS = Map.of(
            ReportStatus.SUBMITTED, Set.of(
                    ReportStatus.TRIAGED, ReportStatus.WITHDRAWN, ReportStatus.DUPLICATE, ReportStatus.CLOSED_NO_ACTION),
            ReportStatus.TRIAGED, Set.of(
                    ReportStatus.UNDER_REVIEW, ReportStatus.WITHDRAWN, ReportStatus.DUPLICATE, ReportStatus.CLOSED_NO_ACTION),
            ReportStatus.UNDER_REVIEW, Set.of(
                    ReportStatus.ACTION_TAKEN, ReportStatus.RESOLVED, ReportStatus.WITHDRAWN, ReportStatus.DUPLICATE, ReportStatus.CLOSED_NO_ACTION),
            ReportStatus.ACTION_TAKEN, Set.of(ReportStatus.RESOLVED, ReportStatus.CLOSED_NO_ACTION),
            ReportStatus.RESOLVED, Set.of(),
            ReportStatus.CLOSED_NO_ACTION, Set.of(),
            ReportStatus.DUPLICATE, Set.of(),
            ReportStatus.WITHDRAWN, Set.of());

    private static final Set<ReportStatus> REQUIRES_ACTIVE_ASSIGNMENT = Set.of(
            ReportStatus.UNDER_REVIEW, ReportStatus.ACTION_TAKEN, ReportStatus.RESOLVED);

    private static final Set<ReportStatus> REMARK_OPTIONAL = Set.of(ReportStatus.TRIAGED);

    private static final Map<ReportStatus, Set<ResolutionReason>> RESOLUTION_REASONS_BY_STATUS = Map.of(
            ReportStatus.RESOLVED, Set.of(
                    ResolutionReason.ACTION_TAKEN, ResolutionReason.REFERRED_ELSEWHERE, ResolutionReason.OTHER),
            ReportStatus.CLOSED_NO_ACTION, Set.of(
                    ResolutionReason.NO_ACTION_WARRANTED, ResolutionReason.INSUFFICIENT_INFORMATION,
                    ResolutionReason.REFERRED_ELSEWHERE, ResolutionReason.OTHER),
            ReportStatus.DUPLICATE, Set.of(
                    ResolutionReason.DUPLICATE_OF_EXISTING_CASE, ResolutionReason.OTHER),
            ReportStatus.WITHDRAWN, Set.of(
                    ResolutionReason.WITHDRAWN_BY_REPORTER, ResolutionReason.OTHER));

    private final ReportRepository reportRepository;
    private final CaseStatusHistoryRepository statusHistoryRepository;
    private final CaseAssignmentRepository assignmentRepository;
    private final AppUserRepository appUserRepository;
    private final ReportService reportService;
    private final NotificationService notificationService;

    public CaseService(
            ReportRepository reportRepository,
            CaseStatusHistoryRepository statusHistoryRepository,
            CaseAssignmentRepository assignmentRepository,
            AppUserRepository appUserRepository,
            ReportService reportService,
            NotificationService notificationService) {
        this.reportRepository = reportRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.assignmentRepository = assignmentRepository;
        this.appUserRepository = appUserRepository;
        this.reportService = reportService;
        this.notificationService = notificationService;
    }

    public record ResponderRef(UUID userId, UserRole role, String displayName) {
        public String label() {
            if (displayName != null && !displayName.isBlank()) {
                return displayName;
            }
            return switch (role) {
                case ICC -> "ICC officer";
                case SECURITY -> "Security officer";
                case ADMIN -> "Administrator";
                case STUDENT -> role.pgValue();
            };
        }
    }

    public record AssignmentView(
            CaseAssignmentEntity assignment,
            ResponderRef assignee,
            ResponderRef assignedBy) {}

    @Transactional
    public CaseStatusHistoryEntity changeStatus(
            AppPrincipal principal,
            String publicRef,
            ReportStatus target,
            String remark,
            ResolutionReason resolutionReason,
            boolean visibleToReporter) {
        ReportEntity report = authorised(principal, publicRef);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        ReportStatus current = report.getCurrentStatus();

        Set<ReportStatus> allowed = CASE_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(target)) {
            throw ApiExceptions.conflict(
                    String.format("A case that is %s cannot become %s.", current.pgValue(), target.pgValue()),
                    Map.of(
                            "status", current.pgValue(),
                            "allowed", allowed.stream().map(ReportStatus::pgValue).sorted().toList()));
        }

        if (!REMARK_OPTIONAL.contains(target) && (remark == null || remark.isBlank())) {
            throw ApiExceptions.validationField(
                    "This transition requires a stated reason.",
                    "remark",
                    "Required for this transition.");
        }

        boolean isTerminal = TERMINAL_STATUSES.contains(target);
        if (isTerminal) {
            if (resolutionReason == null) {
                throw ApiExceptions.validationField(
                        "A terminal status requires a resolution reason.",
                        "resolution_reason",
                        "Required for this transition.");
            }
            Set<ResolutionReason> valid = RESOLUTION_REASONS_BY_STATUS.getOrDefault(target, Set.of());
            if (!valid.contains(resolutionReason)) {
                throw ApiExceptions.validationField(
                        String.format("%s is not a valid reason to close as %s.",
                                resolutionReason.pgValue(), target.pgValue()),
                        "resolution_reason",
                        "Expected one of: " + valid.stream().map(ResolutionReason::pgValue).sorted().toList());
            }
        } else if (resolutionReason != null) {
            throw ApiExceptions.validationField(
                    "A resolution reason may only be given on a terminal transition.",
                    "resolution_reason",
                    "Not allowed for this transition.");
        }

        if (REQUIRES_ACTIVE_ASSIGNMENT.contains(target)
                && assignmentRepository.findByReportIdAndIsActiveTrue(report.getReportId()).isEmpty()) {
            throw ApiExceptions.conflict(
                    target.pgValue() + " requires the case to be assigned first.",
                    Map.of("status", current.pgValue(), "target", target.pgValue()));
        }

        CaseStatusHistoryEntity entry = new CaseStatusHistoryEntity();
        entry.setReportId(report.getReportId());
        entry.setFromStatus(current);
        entry.setToStatus(target);
        entry.setChangedBy(principal.userId());
        entry.setChangedAt(now);
        entry.setRemark(remark);
        entry.setVisibleToReporter(visibleToReporter);
        entry.setResolutionReason(resolutionReason);
        entry = statusHistoryRepository.saveAndFlush(entry);

        if (visibleToReporter) {
            notificationService.notifyStatusChange(report, target);
        }
        return entry;
    }

    @Transactional
    public AssignmentView assign(
            AppPrincipal principal,
            String publicRef,
            UUID assigneeUserId,
            String note) {
        ReportEntity report = authorised(principal, publicRef);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        if (TERMINAL_STATUSES.contains(report.getCurrentStatus())) {
            throw ApiExceptions.conflict(
                    "This case is closed and cannot be reassigned.",
                    Map.of("status", report.getCurrentStatus().pgValue()));
        }

        UUID targetId = assigneeUserId != null ? assigneeUserId : principal.userId();
        ResponderRef target = getResponder(targetId);
        if (target == null) {
            if (targetId.equals(principal.userId())) {
                target = new ResponderRef(principal.userId(), principal.role(), principal.displayName());
            } else {
                throw ApiExceptions.validationField(
                        "That account cannot be assigned a case.",
                        "assignee_user_id",
                        "Unknown, inactive, or a student.");
            }
        }

        ReportAccessContext ctx = reportService.accessContext(report, false);
        if (ctx.routesToRole() != null && target.role() != ctx.routesToRole()) {
            throw ApiExceptions.validationField(
                    String.format("This case is routed to %s; %s cannot be assigned.",
                            ctx.routesToRole().pgValue(), target.role().pgValue()),
                    "assignee_user_id",
                    "Role does not match routing.");
        }

        CaseAssignmentEntity existing = assignmentRepository
                .findByReportIdAndIsActiveTrue(report.getReportId())
                .orElse(null);
        if (existing != null) {
            if (existing.getAssignedTo().equals(target.userId())) {
                boolean isSelf = target.userId().equals(principal.userId());
                throw ApiExceptions.conflict(
                        "This case is already assigned to that person.",
                        Map.of("assignee", isSelf ? "self" : "other"));
            }
            existing.setActive(false);
            existing.setReleasedAt(now);
            assignmentRepository.saveAndFlush(existing);
        }

        CaseAssignmentEntity row = new CaseAssignmentEntity();
        row.setReportId(report.getReportId());
        row.setAssignedTo(target.userId());
        row.setAssignedRole(target.role());
        row.setAssignedBy(principal.userId());
        row.setAssignedAt(now);
        row.setActive(true);
        row.setAssignmentNote(note);
        row = assignmentRepository.saveAndFlush(row);

        if (!target.userId().equals(principal.userId())) {
            notificationService.notifyAssignment(report, target.userId());
        }

        ResponderRef assignedBy = getResponder(principal.userId());
        if (assignedBy == null) {
            assignedBy = new ResponderRef(principal.userId(), principal.role(), principal.displayName());
        }
        return new AssignmentView(row, target, assignedBy);
    }

    @Transactional
    public void unassign(AppPrincipal principal, String publicRef, String note) {
        ReportEntity report = authorised(principal, publicRef);
        CaseAssignmentEntity existing = assignmentRepository
                .findByReportIdAndIsActiveTrue(report.getReportId())
                .orElseThrow(() -> ApiExceptions.notFound("This case has no active assignment."));
        if (note != null && !note.isBlank()) {
            existing.setAssignmentNote(note);
        }
        existing.setActive(false);
        existing.setReleasedAt(OffsetDateTime.now(ZoneOffset.UTC));
        assignmentRepository.saveAndFlush(existing);
    }

    @Transactional(readOnly = true)
    public List<CaseStatusHistoryEntity> fullHistory(UUID reportId) {
        return statusHistoryRepository.findByReportIdOrderByChangedAtAsc(reportId);
    }

    @Transactional(readOnly = true)
    public AssignmentView currentAssignment(UUID reportId) {
        CaseAssignmentEntity row = assignmentRepository.findByReportIdAndIsActiveTrue(reportId).orElse(null);
        if (row == null) {
            return null;
        }
        ResponderRef assignee = getResponder(row.getAssignedTo());
        if (assignee == null) {
            assignee = new ResponderRef(row.getAssignedTo(), row.getAssignedRole(), null);
        }
        ResponderRef assignedBy = row.getAssignedBy() != null ? getResponder(row.getAssignedBy()) : null;
        return new AssignmentView(row, assignee, assignedBy);
    }

    private ReportEntity authorised(AppPrincipal principal, String publicRef) {
        ReportEntity report = reportRepository.findByPublicRef(publicRef)
                .orElseThrow(() -> ApiExceptions.notFound("No such incident."));
        ReportAccessContext ctx = reportService.accessContext(report, false);
        if (!AuthorizationPolicy.canManageCase(principal, ctx)) {
            throw ApiExceptions.notFound("No such incident.");
        }
        return report;
    }

    private ResponderRef getResponder(UUID userId) {
        AppUserEntity user = appUserRepository.findById(userId).orElse(null);
        if (user == null || user.getRole() == UserRole.STUDENT || !user.isActive()) {
            return null;
        }
        return new ResponderRef(user.getUserId(), user.getRole(), user.getDisplayName());
    }
}
