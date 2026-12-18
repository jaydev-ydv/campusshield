package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.ReportStatusType;
import edu.campusshield.domain.enums.PgEnumTypes.ResolutionReasonType;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.ResolutionReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "case_status_history", schema = "core")
public class CaseStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id", nullable = false, updatable = false)
    private Long historyId;

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Type(ReportStatusType.class)
    @Column(name = "from_status")
    private ReportStatus fromStatus;

    @Type(ReportStatusType.class)
    @Column(name = "to_status", nullable = false)
    private ReportStatus toStatus;

    @Column(name = "changed_by")
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false)
    private OffsetDateTime changedAt;

    @Column(name = "remark")
    private String remark;

    @Column(name = "visible_to_reporter", nullable = false)
    private boolean visibleToReporter = true;

    @Type(ResolutionReasonType.class)
    @Column(name = "resolution_reason")
    private ResolutionReason resolutionReason;

    public Long getHistoryId() {
        return historyId;
    }

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public ReportStatus getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(ReportStatus fromStatus) {
        this.fromStatus = fromStatus;
    }

    public ReportStatus getToStatus() {
        return toStatus;
    }

    public void setToStatus(ReportStatus toStatus) {
        this.toStatus = toStatus;
    }

    public UUID getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(UUID changedBy) {
        this.changedBy = changedBy;
    }

    public OffsetDateTime getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(OffsetDateTime changedAt) {
        this.changedAt = changedAt;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public boolean isVisibleToReporter() {
        return visibleToReporter;
    }

    public void setVisibleToReporter(boolean visibleToReporter) {
        this.visibleToReporter = visibleToReporter;
    }

    public ResolutionReason getResolutionReason() {
        return resolutionReason;
    }

    public void setResolutionReason(ResolutionReason resolutionReason) {
        this.resolutionReason = resolutionReason;
    }
}
