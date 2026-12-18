package edu.campusshield.domain.entity;

import edu.campusshield.domain.enums.AuditOutcome;
import edu.campusshield.domain.enums.PgEnumTypes.AuditOutcomeType;
import edu.campusshield.domain.enums.PgEnumTypes.UserRoleType;
import edu.campusshield.domain.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Type;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "access_log", schema = "audit")
public class AccessLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id", nullable = false, updatable = false)
    private Long logId;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Type(UserRoleType.class)
    @Column(name = "actor_role")
    private UserRole actorRole;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "object_type", nullable = false)
    private String objectType;

    @Column(name = "object_id", nullable = false)
    private String objectId;

    @Type(AuditOutcomeType.class)
    @Column(name = "outcome", nullable = false)
    private AuditOutcome outcome;

    @Column(name = "occurred_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime occurredAt;

    @Column(name = "ip_hash")
    private String ipHash;

    @Column(name = "user_agent_hash")
    private String userAgentHash;

    @Column(name = "request_id")
    private UUID requestId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail", columnDefinition = "jsonb")
    private Map<String, Object> detail;

    public Long getLogId() {
        return logId;
    }

    public void setActorUserId(UUID actorUserId) {
        this.actorUserId = actorUserId;
    }

    public void setActorRole(UserRole actorRole) {
        this.actorRole = actorRole;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public void setObjectType(String objectType) {
        this.objectType = objectType;
    }

    public void setObjectId(String objectId) {
        this.objectId = objectId;
    }

    public void setOutcome(AuditOutcome outcome) {
        this.outcome = outcome;
    }

    public void setIpHash(String ipHash) {
        this.ipHash = ipHash;
    }

    public void setUserAgentHash(String userAgentHash) {
        this.userAgentHash = userAgentHash;
    }

    public void setRequestId(UUID requestId) {
        this.requestId = requestId;
    }

    public void setDetail(Map<String, Object> detail) {
        this.detail = detail;
    }
}
