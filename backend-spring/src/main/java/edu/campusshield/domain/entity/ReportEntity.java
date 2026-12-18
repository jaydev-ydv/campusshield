package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.PgEnumTypes.ReportKindType;
import edu.campusshield.domain.enums.PgEnumTypes.ReportStatusType;
import edu.campusshield.domain.enums.PgEnumTypes.ReporterRelationshipType;
import edu.campusshield.domain.enums.PgEnumTypes.RiskBandType;
import edu.campusshield.domain.enums.PgEnumTypes.SubmissionModeType;
import edu.campusshield.domain.enums.ReportKind;
import edu.campusshield.domain.enums.ReportStatus;
import edu.campusshield.domain.enums.ReporterRelationship;
import edu.campusshield.domain.enums.RiskBand;
import edu.campusshield.domain.enums.SubmissionMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "report", schema = "core")
public class ReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Column(name = "public_ref", nullable = false)
    private String publicRef;

    @Type(ReportKindType.class)
    @Column(name = "report_kind", nullable = false, updatable = false)
    private ReportKind reportKind;

    @Type(SubmissionModeType.class)
    @Column(name = "submission_mode", nullable = false, updatable = false)
    private SubmissionMode submissionMode;

    @Type(ReporterRelationshipType.class)
    @Column(name = "reporter_relationship", nullable = false)
    private ReporterRelationship reporterRelationship = ReporterRelationship.AFFECTED;

    @Column(name = "declared_category_id")
    private Short declaredCategoryId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "declared_category_id", insertable = false, updatable = false)
    private ReportCategoryEntity category;

    @Column(name = "location_id", nullable = false)
    private Integer locationId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "location_id", insertable = false, updatable = false)
    private CampusLocationEntity location;

    @Column(name = "location_hint")
    private String locationHint;

    @Column(name = "occurred_at", nullable = false)
    private OffsetDateTime occurredAt;

    @Column(name = "occurred_hour", nullable = false)
    private short occurredHour;

    @Column(name = "occurred_dow", nullable = false)
    private short occurredDow;

    @Column(name = "submitted_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime submittedAt;

    @Column(name = "is_emergency", nullable = false)
    private boolean isEmergency;

    @Column(name = "is_ongoing", nullable = false)
    private boolean isOngoing;

    @Column(name = "reporter_contactable", nullable = false)
    private boolean reporterContactable;

    @Type(ReportStatusType.class)
    @Column(name = "current_status", nullable = false, insertable = false, updatable = false)
    private ReportStatus currentStatus;

    @Column(name = "current_risk_score", precision = 5, scale = 2, insertable = false, updatable = false)
    private BigDecimal currentRiskScore;

    @Type(RiskBandType.class)
    @Column(name = "current_risk_band", insertable = false, updatable = false)
    private RiskBand currentRiskBand;

    @Column(name = "current_cluster_id")
    private UUID currentClusterId;

    @Column(name = "source_language", nullable = false)
    private String sourceLanguage = "en";

    @Column(name = "closed_at", insertable = false, updatable = false)
    private OffsetDateTime closedAt;

    public UUID getReportId() {
        return reportId;
    }

    public String getPublicRef() {
        return publicRef;
    }

    public void setPublicRef(String publicRef) {
        this.publicRef = publicRef;
    }

    public ReportKind getReportKind() {
        return reportKind;
    }

    public void setReportKind(ReportKind reportKind) {
        this.reportKind = reportKind;
    }

    public SubmissionMode getSubmissionMode() {
        return submissionMode;
    }

    public void setSubmissionMode(SubmissionMode submissionMode) {
        this.submissionMode = submissionMode;
    }

    public ReporterRelationship getReporterRelationship() {
        return reporterRelationship;
    }

    public void setReporterRelationship(ReporterRelationship reporterRelationship) {
        this.reporterRelationship = reporterRelationship;
    }

    public Short getDeclaredCategoryId() {
        return declaredCategoryId;
    }

    public void setDeclaredCategoryId(Short declaredCategoryId) {
        this.declaredCategoryId = declaredCategoryId;
    }

    public ReportCategoryEntity getCategory() {
        return category;
    }

    public Integer getLocationId() {
        return locationId;
    }

    public void setLocationId(Integer locationId) {
        this.locationId = locationId;
    }

    public CampusLocationEntity getLocation() {
        return location;
    }

    public String getLocationHint() {
        return locationHint;
    }

    public void setLocationHint(String locationHint) {
        this.locationHint = locationHint;
    }

    public OffsetDateTime getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(OffsetDateTime occurredAt) {
        this.occurredAt = occurredAt;
    }

    public short getOccurredHour() {
        return occurredHour;
    }

    public void setOccurredHour(short occurredHour) {
        this.occurredHour = occurredHour;
    }

    public short getOccurredDow() {
        return occurredDow;
    }

    public void setOccurredDow(short occurredDow) {
        this.occurredDow = occurredDow;
    }

    public OffsetDateTime getSubmittedAt() {
        return submittedAt;
    }

    public boolean isEmergency() {
        return isEmergency;
    }

    public void setEmergency(boolean emergency) {
        isEmergency = emergency;
    }

    public boolean isOngoing() {
        return isOngoing;
    }

    public void setOngoing(boolean ongoing) {
        isOngoing = ongoing;
    }

    public boolean isReporterContactable() {
        return reporterContactable;
    }

    public void setReporterContactable(boolean reporterContactable) {
        this.reporterContactable = reporterContactable;
    }

    public ReportStatus getCurrentStatus() {
        return currentStatus;
    }

    public BigDecimal getCurrentRiskScore() {
        return currentRiskScore;
    }

    public RiskBand getCurrentRiskBand() {
        return currentRiskBand;
    }

    public UUID getCurrentClusterId() {
        return currentClusterId;
    }

    public String getSourceLanguage() {
        return sourceLanguage;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }
}
