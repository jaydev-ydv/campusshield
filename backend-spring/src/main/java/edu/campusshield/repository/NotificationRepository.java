package edu.campusshield.repository;

import edu.campusshield.domain.entity.NotificationEntity;
import edu.campusshield.domain.enums.NotificationAudience;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    @Query("""
            SELECT n FROM NotificationEntity n
            WHERE n.audience = :audience
              AND n.recipientUserId = :userId
              AND (:unreadOnly = false OR n.readAt IS NULL)
            ORDER BY n.createdAt DESC
            """)
    List<NotificationEntity> findForUser(
            @Param("audience") NotificationAudience audience,
            @Param("userId") UUID userId,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable);

    @Query("""
            SELECT count(n) FROM NotificationEntity n
            WHERE n.audience = :audience
              AND n.recipientUserId = :userId
              AND (:unreadOnly = false OR n.readAt IS NULL)
            """)
    long countForUser(
            @Param("audience") NotificationAudience audience,
            @Param("userId") UUID userId,
            @Param("unreadOnly") boolean unreadOnly);

    long countByAudienceAndRecipientUserIdAndReadAtIsNull(
            NotificationAudience audience, UUID recipientUserId);

    Optional<NotificationEntity> findByNotificationIdAndRecipientUserId(
            UUID notificationId, UUID recipientUserId);
}
