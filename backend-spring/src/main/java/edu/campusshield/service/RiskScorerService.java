package edu.campusshield.service;

import edu.campusshield.domain.entity.ReportCategoryEntity;
import edu.campusshield.domain.entity.ReportEntity;
import edu.campusshield.domain.enums.RiskBand;
import edu.campusshield.util.CryptoAndTimeUtils;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class RiskScorerService {

    public static final String SCORER_VERSION = "rules-1.0.0";
    private static final int NIGHT_START_HOUR = 20;
    private static final int NIGHT_END_HOUR = 6;

    private static final Map<String, Integer> WEIGHTS = Map.of(
            "category_severity", 40,
            "emergency", 25,
            "ongoing", 20,
            "recent", 5,
            "night_hours", 5,
            "location_repeat", 5);

    public record RiskResult(
            double score,
            RiskBand band,
            Map<String, Object> factors,
            String scorerVersion) {}

    public RiskResult score(
            ReportEntity report,
            ReportCategoryEntity category,
            String campusTimezone,
            long locationRepeatCount,
            OffsetDateTime now) {
        Map<String, Double> contributions = new LinkedHashMap<>();

        int severity = category != null ? Math.max(1, Math.min(5, category.getBaseSeverity())) : 3;
        double catScore = Math.round(WEIGHTS.get("category_severity") * (severity / 5.0) * 100.0) / 100.0;
        contributions.put("category_severity", catScore);

        if (report.isEmergency()) {
            contributions.put("emergency", (double) WEIGHTS.get("emergency"));
        }
        if (report.isOngoing()) {
            contributions.put("ongoing", (double) WEIGHTS.get("ongoing"));
        }

        double ageMinutes = Math.max(0.0, Duration.between(report.getSubmittedAt(), now).toSeconds() / 60.0);
        if (ageMinutes <= 60.0) {
            contributions.put("recent", (double) WEIGHTS.get("recent"));
        }

        int occurredHour = CryptoAndTimeUtils.campusHourAndDow(report.getOccurredAt(), campusTimezone)[0];
        if (occurredHour >= NIGHT_START_HOUR || occurredHour < NIGHT_END_HOUR) {
            contributions.put("night_hours", (double) WEIGHTS.get("night_hours"));
        }

        if (locationRepeatCount > 0) {
            contributions.put("location_repeat", (double) Math.min(WEIGHTS.get("location_repeat"), locationRepeatCount));
        }

        double sum = contributions.values().stream().mapToDouble(Double::doubleValue).sum();
        double score = Math.round(Math.min(100.0, sum) * 100.0) / 100.0;

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("category_code", category != null ? category.getCode() : null);
        inputs.put("base_severity", severity);
        inputs.put("is_emergency", report.isEmergency());
        inputs.put("is_ongoing", report.isOngoing());
        inputs.put("occurred_hour_campus", occurredHour);
        inputs.put("age_minutes_at_scoring", Math.round(ageMinutes * 10.0) / 10.0);
        inputs.put("other_open_reports_at_location", locationRepeatCount);

        Map<String, Object> factors = new LinkedHashMap<>();
        factors.put("contributions", contributions);
        factors.put("weights", new LinkedHashMap<>(WEIGHTS));
        factors.put("inputs", inputs);
        factors.put("scorer", SCORER_VERSION);
        factors.put("method", "rule_based");
        factors.put("excluded_by_design", List.of(
                "reporter identity",
                "reporter history",
                "how the reporter was involved",
                "narrative content"));
        factors.put("caveat",
                "Triage ordering only. Rule-based, not learned, and not validated against outcomes "
                        + "— no outcome data exists. Not a prediction of harm and not an assessment of any person.");

        return new RiskResult(score, bandFor(score), factors, SCORER_VERSION);
    }

    public static RiskBand bandFor(double score) {
        if (score >= 75.0) return RiskBand.CRITICAL;
        if (score >= 50.0) return RiskBand.HIGH;
        if (score >= 25.0) return RiskBand.MODERATE;
        return RiskBand.LOW;
    }
}
