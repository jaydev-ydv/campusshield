package edu.campusshield.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "report_attribution", schema = "identity")
public class ReportAttributionEntity {

    @Id
    @Column(name = "report_id", nullable = false, updatable = false)
    private UUID reportId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "attributed_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime attributedAt;

    @Column(name = "contact_consent", nullable = false)
    private boolean contactConsent = true;

    @Column(name = "callback_contact")
    private String callbackContact;

    @Column(name = "callback_expires_at")
    private OffsetDateTime callbackExpiresAt;

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public boolean isContactConsent() {
        return contactConsent;
    }

    public void setContactConsent(boolean contactConsent) {
        this.contactConsent = contactConsent;
    }
}
