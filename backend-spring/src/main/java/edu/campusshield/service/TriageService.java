package edu.campusshield.service;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.ModelVersionEntity;
import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.entity.ReportClassificationEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.entity.ReportLinkEntity;
import edu.campusshield.domain.entity.RiskAssessmentEntity;
import edu.campusshield.domain.enums.LinkReview;
import edu.campusshield.domain.enums.LinkType;
import edu.campusshield.domain.enums.MlTask;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.ModelVersionRepository;
import edu.campusshield.repository.ReportCategoryRepository;
import edu.campusshield.repository.ReportClassificationRepository;
import edu.campusshield.repository.ReportLinkRepository;
import edu.campusshield.repository.ReportRepository;
import edu.campusshield.repository.RiskAssessmentRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TriageService {

    private static final Logger log = LoggerFactory.getLogger(TriageService.class);
    private static final int LOCATION_REPEAT_WINDOW_DAYS = 30;
    private static final List<ReportStatus> CLOSED_STATUSES = List.of(
            ReportStatus.RESOLVED, ReportStatus.CLOSED_NO_ACTION, ReportStatus.WITHDRAWN, ReportStatus.DUPLICATE);

    private final RiskScorerService riskScorer;
    private final TextClassifier textClassifier;
    private final ModelVersionRepository modelVersionRepository;
    private final ReportClassificationRepository classificationRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final ReportLinkRepository reportLinkRepository;
    private final ReportCategoryRepository categoryRepository;
    private final ReportRepository reportRepository;
    private final CampusShieldProperties properties;

    public TriageService(
            RiskScorerService riskScorer,
            TextClassifier textClassifier,
            ModelVersionRepository modelVersionRepository,
            ReportClassificationRepository classificationRepository,
            RiskAssessmentRepository riskAssessmentRepository,
            ReportLinkRepository reportLinkRepository,
            ReportCategoryRepository categoryRepository,
            ReportRepository reportRepository,
            CampusShieldProperties properties) {
        this.riskScorer = riskScorer;
        this.textClassifier = textClassifier;
        this.modelVersionRepository = modelVersionRepository;
        this.classificationRepository = classificationRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.reportLinkRepository = reportLinkRepository;
        this.categoryRepository = categoryRepository;
        this.reportRepository = reportRepository;
        this.properties = properties;
    }

    public record RelatedReportView(
            long linkId,
            String publicRef,
            LinkType linkType,
            double similarity,
            String reviewState,
            OffsetDateTime occurredAt,
            String locationName,
            String categoryLabel) {}

    public record TriageView(
            ReportCategoryEntity suggestedCategory,
            Double suggestedConfidence,
            Boolean agreesWithReporter,
            ReportCategoryEntity overriddenCategory,
            String modelName,
            boolean modelTrainedOnRealData,
            Double riskScore,
            String riskBand,
            Map<String, Object> riskFactors,
            List<RelatedReportView> related) {}

    @Transactional
    public void runForReport(ReportEntity report, String narrative, ReportCategoryEntity category) {
        try {
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

            // Optional classification if an active model row is registered in ml.model_version
            modelVersionRepository.findByTaskAndIsActiveTrue(MlTask.CLASSIFICATION)
                    .ifPresent(model -> classifyIfPossible(report, narrative, model));

            long repeatCount = reportRepository.countRecentOpenAtLocation(
                    report.getLocationId(),
                    report.getReportId(),
                    now.minusDays(LOCATION_REPEAT_WINDOW_DAYS),
                    CLOSED_STATUSES);

            RiskScorerService.RiskResult risk = riskScorer.score(
                    report, category, properties.getCampusTimezone(), repeatCount, now);

            riskAssessmentRepository.clearCurrentForReport(report.getReportId());
            RiskAssessmentEntity entity = new RiskAssessmentEntity();
            entity.setReportId(report.getReportId());
            entity.setScore(BigDecimal.valueOf(risk.score()).setScale(2, RoundingMode.HALF_UP));
            entity.setBand(risk.band());
            entity.setScorerVersion(risk.scorerVersion());
            entity.setFactors(risk.factors());
            entity.setCurrent(true);
            entity.setTriggerReason("initial");
            riskAssessmentRepository.saveAndFlush(entity);
        } catch (Exception ex) {
            log.warn("Triage skipped for report {}; the report stands: {}",
                    report.getPublicRef(), ex.getMessage());
        }
    }

    private void classifyIfPossible(ReportEntity report, String narrative, ModelVersionEntity model) {
        if (narrative == null || narrative.isBlank()) {
            return;
        }
        long start = System.nanoTime();
        var suggestionOpt = textClassifier.classify(narrative);
        if (suggestionOpt.isEmpty()) {
            return;
        }
        var suggestion = suggestionOpt.get();
        ReportCategoryEntity predicted = categoryRepository.findByCode(suggestion.categoryCode()).orElse(null);
        if (predicted == null) {
            return;
        }
        int latencyMs = (int) Math.max(0, (System.nanoTime() - start) / 1_000_000L);

        classificationRepository.clearCurrentForReport(report.getReportId());
        ReportClassificationEntity row = new ReportClassificationEntity();
        row.setReportId(report.getReportId());
        row.setModelId(model.getModelId());
        row.setPredictedCategoryId(predicted.getCategoryId());
        row.setConfidence(BigDecimal.valueOf(suggestion.confidence()).setScale(4, RoundingMode.HALF_UP));
        row.setLabelScores(suggestion.labelScores());
        row.setLatencyMs(latencyMs);
        row.setCurrent(true);
        classificationRepository.saveAndFlush(row);
    }

    @Transactional
    public void overrideCategory(ReportEntity report, int categoryId, UUID userId) {
        ReportClassificationEntity classification = classificationRepository
                .findByReportIdAndIsCurrentTrue(report.getReportId())
                .orElseThrow(() -> ApiExceptions.notFound("This report has no category suggestion to correct."));

        if (categoryId <= 0 || categoryId > Short.MAX_VALUE) {
            throw ApiExceptions.validationField(
                    "Unknown or inactive report category.", "category_id", "No such active category.");
        }
        ReportCategoryEntity category = categoryRepository.findByCategoryIdAndIsActiveTrue((short) categoryId)
                .orElseThrow(() -> ApiExceptions.validationField(
                        "Unknown or inactive report category.", "category_id", "No such active category."));

        classification.setOverriddenCategoryId(category.getCategoryId());
        classification.setOverriddenBy(userId);
        classification.setOverriddenAt(OffsetDateTime.now(ZoneOffset.UTC));
        classificationRepository.saveAndFlush(classification);
    }

    @Transactional
    public void reviewLink(
            ReportEntity report,
            long linkId,
            boolean confirmed,
            UUID userId,
            Set<UUID> visibleReportIds) {
        ReportLinkEntity link = reportLinkRepository.findById(linkId)
                .orElseThrow(() -> ApiExceptions.notFound("No such link."));

        UUID otherId;
        if (report.getReportId().equals(link.getReportIdA())) {
            otherId = link.getReportIdB();
        } else if (report.getReportId().equals(link.getReportIdB())) {
            otherId = link.getReportIdA();
        } else {
            throw ApiExceptions.notFound("No such link.");
        }

        if (!visibleReportIds.contains(otherId)) {
            throw ApiExceptions.notFound("No such link.");
        }

        link.setReviewState(confirmed ? LinkReview.CONFIRMED : LinkReview.REJECTED);
        link.setReviewedBy(userId);
        reportLinkRepository.saveAndFlush(link);
    }

    @Transactional(readOnly = true)
    public TriageView viewFor(ReportEntity report, Set<UUID> visibleReportIds) {
        ReportClassificationEntity classification = classificationRepository
                .findByReportIdAndIsCurrentTrue(report.getReportId())
                .orElse(null);
        RiskAssessmentEntity risk = riskAssessmentRepository
                .findByReportIdAndIsCurrentTrue(report.getReportId())
                .orElse(null);

        ReportCategoryEntity suggested = null;
        ReportCategoryEntity overridden = null;
        Double confidence = null;
        String modelName = null;
        boolean realWorld = false;

        if (classification != null) {
            if (classification.getPredictedCategoryId() != null) {
                suggested = categoryRepository.findById(classification.getPredictedCategoryId()).orElse(null);
            }
            if (classification.getOverriddenCategoryId() != null) {
                overridden = categoryRepository.findById(classification.getOverriddenCategoryId()).orElse(null);
            }
            if (classification.getConfidence() != null) {
                confidence = classification.getConfidence().doubleValue();
            }
            ModelVersionEntity model = modelVersionRepository.findById(classification.getModelId()).orElse(null);
            if (model != null) {
                modelName = model.getName() + "@" + model.getVersion();
                realWorld = model.isRealWorldTrained();
            }
        }

        Boolean matches = (suggested == null || report.getDeclaredCategoryId() == null)
                ? null
                : suggested.getCategoryId().equals(report.getDeclaredCategoryId());

        List<ReportLinkEntity> links = reportLinkRepository.findActiveLinksForReport(
                report.getReportId(), LinkReview.REJECTED);
        List<RelatedReportView> related = new ArrayList<>();
        for (ReportLinkEntity link : links) {
            UUID otherId = report.getReportId().equals(link.getReportIdA())
                    ? link.getReportIdB()
                    : link.getReportIdA();
            if (visibleReportIds != null && !visibleReportIds.contains(otherId)) {
                continue;
            }
            ReportEntity other = reportRepository.findById(otherId).orElse(null);
            if (other == null) {
                continue;
            }
            related.add(new RelatedReportView(
                    link.getLinkId(),
                    other.getPublicRef(),
                    link.getLinkType(),
                    link.getSimilarity() != null ? link.getSimilarity().doubleValue() : 0.0,
                    link.getReviewState().pgValue(),
                    other.getOccurredAt(),
                    other.getLocation() != null ? other.getLocation().getName() : "",
                    other.getCategory() != null ? other.getCategory().getLabel() : null));
        }

        return new TriageView(
                suggested,
                confidence,
                matches,
                overridden,
                modelName,
                realWorld,
                risk != null ? risk.getScore().doubleValue() : null,
                risk != null ? risk.getBand().pgValue() : null,
                risk != null ? risk.getFactors() : null,
                related);
    }
}
