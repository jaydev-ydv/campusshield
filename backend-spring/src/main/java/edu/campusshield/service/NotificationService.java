package edu.campusshield.service;

import edu.campusshield.domain.entity.AppUserEntity;
import edu.campusshield.domain.entity.NotificationEntity;
import edu.campusshield.domain.entity.ReportAttributionEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.enums.DeliveryState;
import edu.campusshield.domain.enums.NotificationAudience;
import edu.campusshield.domain.enums.NotificationCategory;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.SubmissionMode;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.AppUserRepository;
import edu.campusshield.repository.NotificationRepository;
import edu.campusshield.repository.ReportAttributionRepository;
import edu.campusshield.repository.ReportRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final Map<ReportStatus, String> STATUS_LABELS = Map.of(
            ReportStatus.SUBMITTED, "received",
            ReportStatus.TRIAGED, "triaged",
            ReportStatus.UNDER_REVIEW, "under review",
            ReportStatus.ACTION_TAKEN, "had action taken",
            ReportStatus.RESOLVED, "resolved",
            ReportStatus.CLOSED_NO_ACTION, "closed",
            ReportStatus.DUPLICATE, "linked to another report",
            ReportStatus.WITHDRAWN, "withdrawn");

    private final NotificationRepository notificationRepository;
    private final ReportAttributionRepository attributionRepository;
    private final ReportRepository reportRepository;
    private final AppUserRepository appUserRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            ReportAttributionRepository attributionRepository,
            ReportRepository reportRepository,
            AppUserRepository appUserRepository) {
        this.notificationRepository = notificationRepository;
        this.attributionRepository = attributionRepository;
        this.reportRepository = reportRepository;
        this.appUserRepository = appUserRepository;
    }

    public record NotificationView(NotificationEntity notification, String relatedPublicRef) {}

    public record NotificationsPage(List<NotificationView> items, long total, long unreadCount) {}

    @Transactional
    public void notifyStatusChange(ReportEntity report, ReportStatus toStatus) {
        if (report.getSubmissionMode() != SubmissionMode.IDENTIFIED) {
            return;
        }
        ReportAttributionEntity attribution = attributionRepository.findById(report.getReportId()).orElse(null);
        if (attribution == null) {
            return;
        }
        String label = STATUS_LABELS.getOrDefault(toStatus, toStatus.pgValue());
        createForUser(
                attribution.getUserId(),
                NotificationCategory.STATUS_UPDATE,
                "Your report status changed",
                String.format("Report %s is now %s.", report.getPublicRef(), label),
                report.getReportId());
    }

    @Transactional
    public void notifyAssignment(ReportEntity report, UUID assigneeUserId) {
        createForUser(
                assigneeUserId,
                NotificationCategory.ASSIGNMENT,
                "A case was assigned to you",
                String.format("You have been assigned %s.", report.getPublicRef()),
                report.getReportId());
    }

    @Transactional
    public void notifyEmergency(ReportEntity report) {
        UserRole routedRole = report.getCategory() != null
                ? report.getCategory().getRoutesToRole()
                : null;
        List<UserRole> targetRoles = (routedRole != null && routedRole.isAuthority())
                ? List.of(routedRole)
                : List.of(UserRole.SECURITY, UserRole.ICC);

        List<AppUserEntity> responders = appUserRepository.findByRoleInAndIsActiveTrue(targetRoles);
        boolean isSos = report.getCategory() != null
                && ReportService.EMERGENCY_SENTINEL_CATEGORY_CODE.equals(report.getCategory().getCode());
        String title = isSos ? "Emergency SOS Alert" : "Emergency Incident Alert";
        String body = isSos
                ? String.format("Emergency SOS reported (%s).", report.getPublicRef())
                : String.format(
                        "Emergency %s reported (%s).",
                        report.getCategory() != null ? report.getCategory().getLabel() : "incident",
                        report.getPublicRef());

        for (AppUserEntity responder : responders) {
            createForUser(
                    responder.getUserId(),
                    NotificationCategory.ALERT,
                    title,
                    body,
                    report.getReportId());
        }
    }

    @Transactional(readOnly = true)
    public NotificationsPage listForUser(UUID userId, boolean unreadOnly, int limit, int offset) {
        PageRequest page = PageRequest.of(offset / limit, limit);
        List<NotificationEntity> rows = notificationRepository.findForUser(
                NotificationAudience.USER, userId, unreadOnly, page);
        long total = notificationRepository.countForUser(NotificationAudience.USER, userId, unreadOnly);
        long unread = notificationRepository.countByAudienceAndRecipientUserIdAndReadAtIsNull(
                NotificationAudience.USER, userId);

        List<NotificationView> views = rows.stream()
                .map(n -> {
                    String publicRef = null;
                    if (n.getRelatedReportId() != null) {
                        publicRef = reportRepository.findById(n.getRelatedReportId())
                                .map(ReportEntity::getPublicRef)
                                .orElse(null);
                    }
                    return new NotificationView(n, publicRef);
                })
                .toList();
        return new NotificationsPage(views, total, unread);
    }

    @Transactional
    public void markRead(UUID notificationId, UUID userId) {
        NotificationEntity row = notificationRepository
                .findByNotificationIdAndRecipientUserId(notificationId, userId)
                .orElseThrow(() -> ApiExceptions.notFound("No such notification."));
        if (row.getReadAt() == null) {
            row.setReadAt(OffsetDateTime.now(ZoneOffset.UTC));
            notificationRepository.save(row);
        }
    }

    private void createForUser(
            UUID userId,
            NotificationCategory category,
            String title,
            String body,
            UUID relatedReportId) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        NotificationEntity row = new NotificationEntity();
        row.setAudience(NotificationAudience.USER);
        row.setRecipientUserId(userId);
        row.setCategory(category);
        row.setTitle(title);
        row.setBody(body);
        row.setRelatedReportId(relatedReportId);
        row.setCreatedAt(now);
        row.setDeliveryState(DeliveryState.SENT);
        row.setSentAt(now);
        notificationRepository.save(row);
    }
}
