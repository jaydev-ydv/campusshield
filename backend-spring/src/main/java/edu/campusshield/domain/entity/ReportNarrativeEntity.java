package edu.campusshield.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "report_narrative", schema = "core")
public class ReportNarrativeEntity {

    @Id
    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Column(name = "narrative")
    private String narrative;

    @Column(name = "narrative_redacted")
    private String narrativeRedacted;

    @Column(name = "redaction_state", nullable = false)
    private String redactionState = "pending";

    @Column(name = "redacted_at")
    private OffsetDateTime redactedAt;

    @Column(name = "word_count")
    private Integer wordCount;

    @Column(name = "retention_policy_key", insertable = false, updatable = false)
    private String retentionPolicyKey;

    @Column(name = "narrative_retention_days_applied", insertable = false, updatable = false)
    private Integer narrativeRetentionDaysApplied;

    @Column(name = "redacted_retention_days_applied", insertable = false, updatable = false)
    private Integer redactedRetentionDaysApplied;

    @Column(name = "narrative_expires_at")
    private OffsetDateTime narrativeExpiresAt;

    @Column(name = "redacted_expires_at")
    private OffsetDateTime redactedExpiresAt;

    @Column(name = "narrative_purged_at")
    private OffsetDateTime narrativePurgedAt;

    @Column(name = "redacted_purged_at")
    private OffsetDateTime redactedPurgedAt;

    @Column(name = "purge_reason")
    private String purgeReason;

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public String getNarrative() {
        return narrative;
    }

    public void setNarrative(String narrative) {
        this.narrative = narrative;
    }

    public Integer getWordCount() {
        return wordCount;
    }

    public void setWordCount(Integer wordCount) {
        this.wordCount = wordCount;
    }

    public OffsetDateTime getNarrativePurgedAt() {
        return narrativePurgedAt;
    }
}
