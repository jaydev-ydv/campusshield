package edu.campusshield.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "report_classification", schema = "ml")
public class ReportClassificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "classification_id", nullable = false, updatable = false)
    private Long classificationId;

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Column(name = "model_id", nullable = false)
    private UUID modelId;

    @Column(name = "predicted_category_id")
    private Short predictedCategoryId;

    @Column(name = "confidence", precision = 5, scale = 4)
    private BigDecimal confidence;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "label_scores", columnDefinition = "jsonb")
    private Map<String, Object> labelScores;

    @Column(name = "inferred_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime inferredAt;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Column(name = "is_current", nullable = false)
    private boolean isCurrent = false;

    @Column(name = "overridden_by")
    private UUID overriddenBy;

    @Column(name = "overridden_category_id")
    private Short overriddenCategoryId;

    @Column(name = "overridden_at")
    private OffsetDateTime overriddenAt;

    public Long getClassificationId() {
        return classificationId;
    }

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public UUID getModelId() {
        return modelId;
    }

    public void setModelId(UUID modelId) {
        this.modelId = modelId;
    }

    public Short getPredictedCategoryId() {
        return predictedCategoryId;
    }

    public void setPredictedCategoryId(Short predictedCategoryId) {
        this.predictedCategoryId = predictedCategoryId;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public Map<String, Object> getLabelScores() {
        return labelScores;
    }

    public void setLabelScores(Map<String, Object> labelScores) {
        this.labelScores = labelScores;
    }

    public Integer getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(Integer latencyMs) {
        this.latencyMs = latencyMs;
    }

    public boolean isCurrent() {
        return isCurrent;
    }

    public void setCurrent(boolean current) {
        isCurrent = current;
    }

    public UUID getOverriddenBy() {
        return overriddenBy;
    }

    public void setOverriddenBy(UUID overriddenBy) {
        this.overriddenBy = overriddenBy;
    }

    public Short getOverriddenCategoryId() {
        return overriddenCategoryId;
    }

    public void setOverriddenCategoryId(Short overriddenCategoryId) {
        this.overriddenCategoryId = overriddenCategoryId;
    }

    public OffsetDateTime getOverriddenAt() {
        return overriddenAt;
    }

    public void setOverriddenAt(OffsetDateTime overriddenAt) {
        this.overriddenAt = overriddenAt;
    }
}
