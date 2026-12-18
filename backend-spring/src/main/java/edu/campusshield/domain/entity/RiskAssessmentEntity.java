package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.RiskBandType;
import edu.campusshield.domain.enums.RiskBand;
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
import org.hibernate.annotations.Type;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "risk_assessment", schema = "core")
public class RiskAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "assessment_id", nullable = false, updatable = false)
    private Long assessmentId;

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Column(name = "score", nullable = false, precision = 5, scale = 2)
    private BigDecimal score;

    @Type(RiskBandType.class)
    @Column(name = "band", nullable = false)
    private RiskBand band;

    @Column(name = "scorer_version", nullable = false)
    private String scorerVersion;

    @Column(name = "model_id")
    private UUID modelId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "factors", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> factors;

    @Column(name = "computed_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime computedAt;

    @Column(name = "is_current", nullable = false)
    private boolean isCurrent = true;

    @Column(name = "trigger_reason")
    private String triggerReason;

    public Long getAssessmentId() {
        return assessmentId;
    }

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public RiskBand getBand() {
        return band;
    }

    public void setBand(RiskBand band) {
        this.band = band;
    }

    public String getScorerVersion() {
        return scorerVersion;
    }

    public void setScorerVersion(String scorerVersion) {
        this.scorerVersion = scorerVersion;
    }

    public Map<String, Object> getFactors() {
        return factors;
    }

    public void setFactors(Map<String, Object> factors) {
        this.factors = factors;
    }

    public boolean isCurrent() {
        return isCurrent;
    }

    public void setCurrent(boolean current) {
        isCurrent = current;
    }

    public String getTriggerReason() {
        return triggerReason;
    }

    public void setTriggerReason(String triggerReason) {
        this.triggerReason = triggerReason;
    }
}
