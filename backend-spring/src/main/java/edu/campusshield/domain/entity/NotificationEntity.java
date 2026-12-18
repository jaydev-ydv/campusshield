package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.DeliveryState;
import edu.campusshield.domain.enums.NotificationAudience;
import edu.campusshield.domain.enums.NotificationCategory;
import edu.campusshield.domain.enums.PgEnumTypes.DeliveryStateType;
import edu.campusshield.domain.enums.PgEnumTypes.NotificationAudienceType;
import edu.campusshield.domain.enums.PgEnumTypes.NotificationCategoryType;
import edu.campusshield.domain.enums.PgEnumTypes.UserRoleType;
import edu.campusshield.domain.enums.UserRole;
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
@Table(name = "notification", schema = "notify")
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "notification_id", nullable = false, updatable = false)
    private UUID notificationId;

    @Type(NotificationAudienceType.class)
    @Column(name = "audience", nullable = false)
    private NotificationAudience audience;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Type(UserRoleType.class)
    @Column(name = "recipient_role")
    private UserRole recipientRole;

    @Column(name = "recipient_zone_id")
    private Integer recipientZoneId;

    @Type(NotificationCategoryType.class)
    @Column(name = "category", nullable = false)
    private NotificationCategory category;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "body", nullable = false)
    private String body;

    @Column(name = "related_report_id")
    private UUID relatedReportId;

    @Column(name = "related_hotspot_id")
    private UUID relatedHotspotId;

    @Column(name = "related_alert_id")
    private UUID relatedAlertId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Type(DeliveryStateType.class)
    @Column(name = "delivery_state", nullable = false)
    private DeliveryState deliveryState = DeliveryState.PENDING;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "read_at")
    private OffsetDateTime readAt;

    @Column(name = "fcm_message_id")
    private String fcmMessageId;

    public UUID getNotificationId() {
        return notificationId;
    }

    public NotificationAudience getAudience() {
        return audience;
    }

    public void setAudience(NotificationAudience audience) {
        this.audience = audience;
    }

    public UUID getRecipientUserId() {
        return recipientUserId;
    }

    public void setRecipientUserId(UUID recipientUserId) {
        this.recipientUserId = recipientUserId;
    }

    public NotificationCategory getCategory() {
        return category;
    }

    public void setCategory(NotificationCategory category) {
        this.category = category;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public UUID getRelatedReportId() {
        return relatedReportId;
    }

    public void setRelatedReportId(UUID relatedReportId) {
        this.relatedReportId = relatedReportId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public DeliveryState getDeliveryState() {
        return deliveryState;
    }

    public void setDeliveryState(DeliveryState deliveryState) {
        this.deliveryState = deliveryState;
    }

    public OffsetDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(OffsetDateTime sentAt) {
        this.sentAt = sentAt;
    }

    public OffsetDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(OffsetDateTime readAt) {
        this.readAt = readAt;
    }
}
