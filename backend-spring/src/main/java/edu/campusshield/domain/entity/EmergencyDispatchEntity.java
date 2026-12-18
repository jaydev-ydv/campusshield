package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.DispatchState;
import edu.campusshield.domain.enums.PgEnumTypes.DispatchStateType;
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
@Table(name = "emergency_dispatch", schema = "core")
public class EmergencyDispatchEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "dispatch_id", nullable = false, updatable = false)
    private UUID dispatchId;

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Type(DispatchStateType.class)
    @Column(name = "state", nullable = false)
    private DispatchState state = DispatchState.PENDING;

    @Column(name = "raised_at", nullable = false)
    private OffsetDateTime raisedAt;

    @Column(name = "acknowledged_at")
    private OffsetDateTime acknowledgedAt;

    @Column(name = "acknowledged_by")
    private UUID acknowledgedBy;

    @Column(name = "dispatched_at")
    private OffsetDateTime dispatchedAt;

    @Column(name = "on_scene_at")
    private OffsetDateTime onSceneAt;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "responder_note")
    private String responderNote;

    @Column(name = "public_note")
    private String publicNote;

    @Column(name = "contact_attempted", nullable = false)
    private boolean contactAttempted = false;

    @Column(name = "outcome_summary")
    private String outcomeSummary;

    public UUID getDispatchId() {
        return dispatchId;
    }

    public UUID getReportId() {
        return reportId;
    }

    public void setReportId(UUID reportId) {
        this.reportId = reportId;
    }

    public DispatchState getState() {
        return state;
    }

    public void setState(DispatchState state) {
        this.state = state;
    }

    public OffsetDateTime getRaisedAt() {
        return raisedAt;
    }

    public void setRaisedAt(OffsetDateTime raisedAt) {
        this.raisedAt = raisedAt;
    }

    public OffsetDateTime getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public void setAcknowledgedAt(OffsetDateTime acknowledgedAt) {
        this.acknowledgedAt = acknowledgedAt;
    }

    public UUID getAcknowledgedBy() {
        return acknowledgedBy;
    }

    public void setAcknowledgedBy(UUID acknowledgedBy) {
        this.acknowledgedBy = acknowledgedBy;
    }

    public OffsetDateTime getDispatchedAt() {
        return dispatchedAt;
    }

    public void setDispatchedAt(OffsetDateTime dispatchedAt) {
        this.dispatchedAt = dispatchedAt;
    }

    public OffsetDateTime getOnSceneAt() {
        return onSceneAt;
    }

    public void setOnSceneAt(OffsetDateTime onSceneAt) {
        this.onSceneAt = onSceneAt;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(OffsetDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public String getResponderNote() {
        return responderNote;
    }

    public void setResponderNote(String responderNote) {
        this.responderNote = responderNote;
    }
}
