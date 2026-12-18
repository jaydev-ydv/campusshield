package edu.campusshield.service;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.CampusLocationEntity;
import edu.campusshield.domain.entity.CaseAssignmentEntity;
import edu.campusshield.domain.entity.CaseStatusHistoryEntity;
import edu.campusshield.domain.entity.ReportAccessTokenEntity;
import edu.campusshield.domain.entity.ReportAttributionEntity;
import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.entity.ReportLocationDetailEntity;
import edu.campusshield.domain.entity.ReportNarrativeEntity;
import edu.campusshield.domain.entity.SubmissionQuotaEntity;
import edu.campusshield.domain.enums.CoordinateStatus;
import edu.campusshield.domain.enums.LocationSignalSource;
import edu.campusshield.domain.enums.ReportKind;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.ReporterRelationship;
import edu.campusshield.domain.enums.SubmissionMode;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.CampusLocationRepository;
import edu.campusshield.repository.CaseAssignmentRepository;
import edu.campusshield.repository.CaseStatusHistoryRepository;
import edu.campusshield.repository.EvidenceObjectRepository;
import edu.campusshield.repository.ReportAccessTokenRepository;
import edu.campusshield.repository.ReportAttributionRepository;
import edu.campusshield.repository.ReportCategoryRepository;
import edu.campusshield.repository.ReportLocationDetailRepository;
import edu.campusshield.repository.ReportNarrativeRepository;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.repository.SubmissionQuotaRepository;
import edu.campusshield.repository.SystemPolicyRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.AuthorizationPolicy;
import edu.campusshield.security.ReportAccessContext;
import edu.campusshield.util.CryptoAndTimeUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    private static final int MAX_REF_ATTEMPTS = 5;
    private static final long FUTURE_TOLERANCE_SECONDS = 120L;
    private static final long EMERGENCY_DEDUP_SECONDS = 120L;
    private static final long EMERGENCY_OCCURRED_AT_MARGIN_SECONDS = 5L;

    public static final String EMERGENCY_SENTINEL_LOCATION_CODE = "SYS-UNSPECIFIED";
    public static final String EMERGENCY_SENTINEL_CATEGORY_CODE = "SOS_EMERGENCY";
    private static final String EMERGENCY_NARRATIVE_PLACEHOLDER =
            "Emergency SOS triggered by the reporter. No further details were provided at the time of the alert.";

    @PersistenceContext
    private EntityManager entityManager;

    private final ReportRepository reportRepository;
    private final ReportNarrativeRepository narrativeRepository;
    private final ReportAttributionRepository attributionRepository;
    private final ReportAccessTokenRepository accessTokenRepository;
    private final ReportLocationDetailRepository locationDetailRepository;
    private final CaseStatusHistoryRepository statusHistoryRepository;
    private final CaseAssignmentRepository caseAssignmentRepository;
    private final SubmissionQuotaRepository quotaRepository;
    private final CampusLocationRepository locationRepository;
    private final ReportCategoryRepository categoryRepository;
    private final SystemPolicyRepository policyRepository;
    private final EvidenceObjectRepository evidenceObjectRepository;
    private final EvidenceService evidenceService;
    private final LocationResolverService locationResolver;
    private final TriageService triageService;
    private final NotificationService notificationService;
    private final CampusShieldProperties properties;

    public ReportService(
            ReportRepository reportRepository,
            ReportNarrativeRepository narrativeRepository,
            ReportAttributionRepository attributionRepository,
            ReportAccessTokenRepository accessTokenRepository,
            ReportLocationDetailRepository locationDetailRepository,
            CaseStatusHistoryRepository statusHistoryRepository,
            CaseAssignmentRepository caseAssignmentRepository,
            SubmissionQuotaRepository quotaRepository,
            CampusLocationRepository locationRepository,
            ReportCategoryRepository categoryRepository,
            SystemPolicyRepository policyRepository,
            EvidenceObjectRepository evidenceObjectRepository,
            EvidenceService evidenceService,
            LocationResolverService locationResolver,
            TriageService triageService,
            NotificationService notificationService,
            CampusShieldProperties properties) {
        this.reportRepository = reportRepository;
        this.narrativeRepository = narrativeRepository;
        this.attributionRepository = attributionRepository;
        this.accessTokenRepository = accessTokenRepository;
        this.locationDetailRepository = locationDetailRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.caseAssignmentRepository = caseAssignmentRepository;
        this.quotaRepository = quotaRepository;
        this.locationRepository = locationRepository;
        this.categoryRepository = categoryRepository;
        this.policyRepository = policyRepository;
        this.evidenceObjectRepository = evidenceObjectRepository;
        this.evidenceService = evidenceService;
        this.locationResolver = locationResolver;
        this.triageService = triageService;
        this.notificationService = notificationService;
        this.properties = properties;
    }

    public record ReportSubmission(
            Short categoryId,
            Integer locationId,
            OffsetDateTime occurredAt,
            String narrative,
            boolean anonymous,
            ReporterRelationship reporterRelationship,
            String locationHint,
            boolean isEmergency,
            boolean isOngoing,
            boolean contactConsent,
            List<String> evidenceTokens,
            LocationResolverService.LocationSignal deviceLocation) {}

    public record SubmissionResult(
            ReportEntity report,
            String accessToken,
            ReportLocationDetailEntity locationDetail,
            String locationStatus) {}

    public record ReportDetail(
            ReportEntity report,
            String narrative,
            boolean narrativeAvailable,
            String narrativeWithheldReason,
            long evidenceCount,
            List<CaseStatusHistoryEntity> statusHistory) {}

    public record ReportsPage(List<ReportEntity> items, long total) {}

    @Transactional
    public SubmissionResult submit(AppPrincipal principal, ReportSubmission submission) {
        if (!AuthorizationPolicy.canCreateReport(principal)) {
            throw ApiExceptions.forbidden("This account cannot file reports.");
        }
        CampusLocationEntity location = locationRepository
                .findActiveById(submission.locationId(), CoordinateStatus.PROVISIONAL)
                .orElseThrow(() -> ApiExceptions.validationField(
                        "Unknown or inactive campus location.",
                        "location_id",
                        "No such active location."));
        return createReport(principal, submission, location);
    }

    @Transactional
    public SubmissionResult submitSos(
            AppPrincipal principal,
            Double latitude,
            Double longitude,
            Double accuracy,
            OffsetDateTime capturedAt,
            ReporterRelationship relationship) {
        if (!AuthorizationPolicy.canCreateReport(principal)) {
            throw ApiExceptions.forbidden("This account cannot file reports.");
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        // Duplicate-press protection within 120s for this reporter's SOS triggers
        List<ReportEntity> recent = reportRepository.findOwnedByUser(
                principal.userId(), PageRequest.of(0, 1));
        if (!recent.isEmpty()) {
            ReportEntity latest = recent.getFirst();
            boolean isRecentSos = latest.isEmergency()
                    && latest.getCategory() != null
                    && EMERGENCY_SENTINEL_CATEGORY_CODE.equals(latest.getCategory().getCode())
                    && Duration.between(latest.getSubmittedAt(), now).getSeconds() < EMERGENCY_DEDUP_SECONDS;
            if (isRecentSos) {
                ReportLocationDetailEntity detail = locationDetailRepository
                        .findById(latest.getReportId())
                        .orElse(null);
                String status;
                if (detail != null
                        && detail.getSource() == LocationSignalSource.DEVICE_GPS
                        && detail.getSignalLatitude() != null) {
                    status = "gps_captured";
                } else if (!EMERGENCY_SENTINEL_LOCATION_CODE.equals(latest.getLocation().getCode())) {
                    status = "manual";
                } else {
                    status = "unavailable";
                }
                return new SubmissionResult(latest, null, detail, status);
            }
        }

        LocationResolverService.LocationSignal signal = null;
        CampusLocationEntity location = null;
        if (latitude != null && longitude != null) {
            signal = new LocationResolverService.LocationSignal(
                    latitude,
                    longitude,
                    LocationSignalSource.DEVICE_GPS,
                    capturedAt != null ? capturedAt : now,
                    accuracy);
            location = locationResolver.nearestVerifiedLocation(
                    latitude,
                    longitude,
                    locationRepository.findActiveLocations(CoordinateStatus.PROVISIONAL, null));
        }
        if (location == null) {
            location = locationRepository.findByCode(EMERGENCY_SENTINEL_LOCATION_CODE)
                    .orElseThrow(() -> new IllegalStateException(
                            "Emergency sentinel location " + EMERGENCY_SENTINEL_LOCATION_CODE + " is missing."));
        }

        ReportCategoryEntity category = categoryRepository.findByCode(EMERGENCY_SENTINEL_CATEGORY_CODE)
                .orElseThrow(() -> new IllegalStateException(
                        "Emergency sentinel category " + EMERGENCY_SENTINEL_CATEGORY_CODE + " is missing."));

        ReportSubmission sosSubmission = new ReportSubmission(
                category.getCategoryId(),
                location.getLocationId(),
                now.minusSeconds(EMERGENCY_OCCURRED_AT_MARGIN_SECONDS),
                EMERGENCY_NARRATIVE_PLACEHOLDER,
                false,
                relationship != null ? relationship : ReporterRelationship.AFFECTED,
                null,
                true,
                false,
                true,
                List.of(),
                signal);

        SubmissionResult result = createReport(principal, sosSubmission, location);
        return result;
    }

    private SubmissionResult createReport(
            AppPrincipal principal,
            ReportSubmission submission,
            CampusLocationEntity location) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        ReportCategoryEntity category = null;
        if (submission.categoryId() != null) {
            category = categoryRepository.findByCategoryIdAndIsActiveTrue(submission.categoryId())
                    .orElseThrow(() -> ApiExceptions.validationField(
                            "Unknown or inactive report category.",
                            "category_id",
                            "No such active category."));
        } else if (!submission.isEmergency()) {
            throw ApiExceptions.validationField(
                    "category_id is required unless the report is an emergency.",
                    "category_id",
                    "Required.");
        }

        if (Duration.between(now, submission.occurredAt()).getSeconds() > FUTURE_TOLERANCE_SECONDS) {
            throw ApiExceptions.validationField(
                    "occurred_at cannot be in the future.",
                    "occurred_at",
                    "Timestamp is in the future.");
        }
        // Absorb minor client/DB clock skew within the tolerance window so
        // PostgreSQL's CHECK (occurred_at <= submitted_at) does not reject valid reports.
        OffsetDateTime effectiveOccurredAt = submission.occurredAt().isAfter(now.minusSeconds(1))
                ? now.minusSeconds(1)
                : submission.occurredAt();

        if (submission.isEmergency() && category != null && !category.isEmergencyEligible()) {
            throw ApiExceptions.validationField(
                    "This category cannot be raised as an emergency.",
                    "is_emergency",
                    category.getLabel() + " is not emergency-eligible.");
        }
        if (submission.isOngoing() && !submission.isEmergency()) {
            throw ApiExceptions.validationField(
                    "is_ongoing may only be set on an emergency report.",
                    "is_ongoing",
                    "Requires is_emergency to be true.");
        }

        if (!submission.isEmergency()) {
            enforceQuota(principal, now.toLocalDate());
        }

        int[] hourAndDow = CryptoAndTimeUtils.campusHourAndDow(
                effectiveOccurredAt, properties.getCampusTimezone());
        SubmissionMode mode = submission.anonymous() ? SubmissionMode.ANONYMOUS : SubmissionMode.IDENTIFIED;

        ReportEntity report = new ReportEntity();
        report.setPublicRef(allocatePublicRef(now));
        report.setReportKind(category != null ? category.getKind() : ReportKind.INCIDENT);
        report.setSubmissionMode(mode);
        report.setReporterRelationship(
                submission.reporterRelationship() != null
                        ? submission.reporterRelationship()
                        : ReporterRelationship.AFFECTED);
        report.setDeclaredCategoryId(category != null ? category.getCategoryId() : null);
        report.setLocationId(location.getLocationId());
        report.setLocationHint(submission.locationHint());
        report.setOccurredAt(effectiveOccurredAt);
        report.setOccurredHour((short) hourAndDow[0]);
        report.setOccurredDow((short) hourAndDow[1]);
        report.setEmergency(submission.isEmergency());
        report.setOngoing(submission.isOngoing());
        report.setReporterContactable(false);
        report = reportRepository.saveAndFlush(report);

        ReportNarrativeEntity narrativeEntity = new ReportNarrativeEntity();
        narrativeEntity.setReportId(report.getReportId());
        narrativeEntity.setNarrative(submission.narrative());
        narrativeEntity.setWordCount(submission.narrative().trim().isEmpty()
                ? 0
                : submission.narrative().trim().split("\\s+").length);
        narrativeRepository.saveAndFlush(narrativeEntity);

        CaseStatusHistoryEntity initialStatus = new CaseStatusHistoryEntity();
        initialStatus.setReportId(report.getReportId());
        initialStatus.setFromStatus(null);
        initialStatus.setToStatus(ReportStatus.SUBMITTED);
        initialStatus.setChangedBy(null);
        initialStatus.setChangedAt(now);
        initialStatus.setRemark("Report submitted.");
        initialStatus.setVisibleToReporter(true);
        statusHistoryRepository.saveAndFlush(initialStatus);

        String rawAccessToken = null;
        if (mode == SubmissionMode.IDENTIFIED) {
            ReportAttributionEntity attr = new ReportAttributionEntity();
            attr.setReportId(report.getReportId());
            attr.setUserId(principal.userId());
            attr.setContactConsent(submission.contactConsent());
            attributionRepository.saveAndFlush(attr);
        } else {
            rawAccessToken = CryptoAndTimeUtils.generateTokenHex16();
            int ttlDays = policyInt("anonymous_token_ttl_days", properties.getAnonymousTokenTtlDays());
            ReportAccessTokenEntity tokenEntity = new ReportAccessTokenEntity();
            tokenEntity.setTokenHash(CryptoAndTimeUtils.sha256Hex(rawAccessToken));
            tokenEntity.setReportId(report.getReportId());
            tokenEntity.setExpiresAt(now.plusDays(ttlDays));
            accessTokenRepository.saveAndFlush(tokenEntity);
        }

        EvidenceService.AttachResult attachResult = evidenceService.attachAllWithSignal(
                submission.evidenceTokens(),
                report.getReportId(),
                properties.getMaxEvidencePerReport());
        LocationResolverService.LocationSignal signal = attachResult.firstPhotoSignal() != null
                ? attachResult.firstPhotoSignal()
                : submission.deviceLocation();

        int radiusM = policyInt(
                "location_corroboration_radius_m",
                LocationResolverService.DEFAULT_CORROBORATION_RADIUS_M);
        LocationResolverService.ResolvedLocation resolved = locationResolver.resolve(location, signal, radiusM);
        ReportLocationDetailEntity locDetail = saveLocationDetail(report.getReportId(), resolved);

        incrementQuota(principal.userId(), now.toLocalDate());

        // Refresh report so DB triggers (reporter_contactable, current_status, submitted_at, category, location)
        // are reflected before triage & serialization.
        entityManager.flush();
        entityManager.refresh(report);

        triageService.runForReport(report, submission.narrative(), category);
        entityManager.flush();
        entityManager.refresh(report);

        if (report.isEmergency()) {
            notificationService.notifyEmergency(report);
        }

        String locationStatus;
        if (EMERGENCY_SENTINEL_LOCATION_CODE.equals(location.getCode())) {
            locationStatus = (signal != null && signal.source() == LocationSignalSource.DEVICE_GPS)
                    ? "gps_captured"
                    : "unavailable";
        } else if (signal != null && signal.source() == LocationSignalSource.DEVICE_GPS) {
            locationStatus = "gps_captured";
        } else {
            locationStatus = "manual";
        }

        log.info("Report {} created (mode={}, emergency={})",
                report.getPublicRef(), mode.pgValue(), submission.isEmergency());
        return new SubmissionResult(report, rawAccessToken, locDetail, locationStatus);
    }

    private ReportLocationDetailEntity saveLocationDetail(
            UUID reportId,
            LocationResolverService.ResolvedLocation resolved) {
        ReportLocationDetailEntity detail = new ReportLocationDetailEntity();
        detail.setReportId(reportId);
        detail.setResolution(resolved.resolution());
        detail.setSource(resolved.source());
        if (resolved.signalLatitude() != null) {
            detail.setSignalLatitude(BigDecimal.valueOf(resolved.signalLatitude()).setScale(6, RoundingMode.HALF_UP));
        }
        if (resolved.signalLongitude() != null) {
            detail.setSignalLongitude(BigDecimal.valueOf(resolved.signalLongitude()).setScale(6, RoundingMode.HALF_UP));
        }
        detail.setDistanceM(resolved.distanceM());
        if (resolved.signalAccuracyM() != null) {
            detail.setSignalAccuracyM(BigDecimal.valueOf(resolved.signalAccuracyM()).setScale(2, RoundingMode.HALF_UP));
        }
        detail.setSignalCapturedAt(resolved.signalCapturedAt());
        detail.setConflictNote(resolved.conflictNote());
        return locationDetailRepository.saveAndFlush(detail);
    }

    private void enforceQuota(AppPrincipal principal, LocalDate today) {
        int limit = policyInt("daily_report_quota", 5);
        int used = quotaRepository.findById(new SubmissionQuotaEntity.QuotaId(principal.userId(), today))
                .map(q -> (int) q.getSubmittedCount())
                .orElse(0);
        if (used >= limit) {
            throw ApiExceptions.quotaExceeded(
                    "You have reached today's limit of " + limit + " reports.", limit, used);
        }
    }

    private void incrementQuota(UUID userId, LocalDate today) {
        SubmissionQuotaEntity.QuotaId id = new SubmissionQuotaEntity.QuotaId(userId, today);
        SubmissionQuotaEntity row = quotaRepository.findById(id).orElse(null);
        if (row == null) {
            row = new SubmissionQuotaEntity();
            row.setUserId(userId);
            row.setQuotaDate(today);
            row.setSubmittedCount((short) 1);
        } else {
            row.setSubmittedCount((short) (row.getSubmittedCount() + 1));
        }
        quotaRepository.saveAndFlush(row);
    }

    private String allocatePublicRef(OffsetDateTime now) {
        for (int i = 0; i < MAX_REF_ATTEMPTS; i++) {
            String candidate = CryptoAndTimeUtils.generatePublicRef(now);
            if (!reportRepository.existsByPublicRef(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not allocate a unique public reference");
    }

    private int policyInt(String key, int defaultValue) {
        return policyRepository.findById(key)
                .map(p -> {
                    try {
                        return Integer.parseInt(p.getPolicyValue());
                    } catch (NumberFormatException ex) {
                        return defaultValue;
                    }
                })
                .orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public ReportsPage listOwnReports(AppPrincipal principal, int limit, int offset) {
        PageRequest page = PageRequest.of(offset / limit, limit);
        List<ReportEntity> items = reportRepository.findOwnedByUser(principal.userId(), page);
        long total = attributionRepository.countByUserId(principal.userId());
        return new ReportsPage(items, total);
    }

    @Transactional
    public ReportDetail getReportDetail(AppPrincipal principal, String publicRef, String rawToken) {
        ReportEntity report = reportRepository.findByPublicRef(publicRef)
                .orElseThrow(() -> ApiExceptions.notFound("No report exists with that reference."));

        boolean tokenValid = resolveAndRecordToken(report.getReportId(), rawToken);
        ReportAccessContext ctx = accessContext(report, tokenValid);

        if (!AuthorizationPolicy.canViewReport(principal, ctx)) {
            throw ApiExceptions.notFound("No report exists with that reference.");
        }

        String narrativeText = null;
        String withheld = null;
        ReportNarrativeEntity record = narrativeRepository.findById(report.getReportId()).orElse(null);

        if (!AuthorizationPolicy.canViewNarrative(principal, ctx)) {
            withheld = "not_authorised";
        } else if (record == null) {
            withheld = "missing";
        } else if (record.getNarrativePurgedAt() != null) {
            withheld = "purged";
        } else {
            narrativeText = record.getNarrative();
        }

        long evidenceCount = evidenceObjectRepository.countByReportIdAndIsPurgedFalse(report.getReportId());
        List<CaseStatusHistoryEntity> history = statusHistoryRepository
                .findByReportIdAndVisibleToReporterTrueOrderByChangedAtAsc(report.getReportId());

        return new ReportDetail(
                report,
                narrativeText,
                narrativeText != null,
                withheld,
                evidenceCount,
                history);
    }

    @Transactional(readOnly = true)
    public ReportEntity getReportForReporter(AppPrincipal principal, String publicRef) {
        ReportEntity report = reportRepository.findByPublicRef(publicRef)
                .orElseThrow(() -> ApiExceptions.notFound("No report exists with that reference."));
        ReportAccessContext ctx = accessContext(report, false);
        if (!AuthorizationPolicy.canAttachEvidence(principal, ctx)) {
            throw ApiExceptions.notFound("No report exists with that reference.");
        }
        return report;
    }

    @Transactional(readOnly = true)
    public ReportAccessContext accessContext(ReportEntity report, boolean viaToken) {
        UUID reporterUserId = null;
        if (report.getSubmissionMode() == SubmissionMode.IDENTIFIED) {
            reporterUserId = attributionRepository.findById(report.getReportId())
                    .map(ReportAttributionEntity::getUserId)
                    .orElse(null);
        }
        ReportCategoryEntity category = report.getCategory();
        UUID assignedTo = caseAssignmentRepository.findByReportIdAndIsActiveTrue(report.getReportId())
                .map(CaseAssignmentEntity::getAssignedTo)
                .orElse(null);

        return new ReportAccessContext(
                report.getReportId(),
                category != null ? category.getRoutesToRole() : null,
                category != null && category.isRequiresConfidentiality(),
                reporterUserId,
                assignedTo,
                viaToken,
                report.isEmergency());
    }

    public boolean resolveAndRecordToken(UUID reportId, String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return false;
        }
        String hash = CryptoAndTimeUtils.sha256Hex(rawToken);
        ReportAccessTokenEntity token = accessTokenRepository.findById(hash).orElse(null);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (token == null
                || token.getRevokedAt() != null
                || (token.getExpiresAt() != null && !token.getExpiresAt().isAfter(now))
                || !token.getReportId().equals(reportId)) {
            return false;
        }
        accessTokenRepository.recordUse(hash, now);
        return true;
    }
}
