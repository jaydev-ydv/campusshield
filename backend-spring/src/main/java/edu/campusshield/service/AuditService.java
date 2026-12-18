package edu.campusshield.service;

import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.AccessLogEntity;
import edu.campusshield.domain.enums.AuditOutcome;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.repository.AccessLogRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.util.CryptoAndTimeUtils;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AccessLogRepository accessLogRepository;
    private final CampusShieldProperties properties;

    public AuditService(AccessLogRepository accessLogRepository, CampusShieldProperties properties) {
        this.accessLogRepository = accessLogRepository;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void recordSuccess(
            String action,
            String objectType,
            String objectId,
            AppPrincipal principal,
            String requestId,
            String remoteIp,
            String userAgent,
            Map<String, Object> detail) {
        save(action, objectType, objectId, AuditOutcome.SUCCESS, principal, requestId, remoteIp, userAgent, detail);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDenied(
            String action,
            String objectType,
            String objectId,
            AppPrincipal principal,
            String requestId,
            Map<String, Object> detail) {
        save(action, objectType, objectId, AuditOutcome.DENIED, principal, requestId, null, null, detail);
    }

    private void save(
            String action,
            String objectType,
            String objectId,
            AuditOutcome outcome,
            AppPrincipal principal,
            String requestId,
            String remoteIp,
            String userAgent,
            Map<String, Object> detail) {
        AccessLogEntity row = new AccessLogEntity();
        row.setAction(action);
        row.setObjectType(objectType);
        row.setObjectId(objectId);
        row.setOutcome(outcome);
        if (principal != null) {
            row.setActorUserId(principal.userId());
            row.setActorRole(principal.role());
        }
        String pepper = properties.getAuditIpPepper();
        row.setIpHash(CryptoAndTimeUtils.hmacSha256Hex(remoteIp, pepper));
        row.setUserAgentHash(CryptoAndTimeUtils.hmacSha256Hex(userAgent, pepper));
        row.setRequestId(parseUuidOrNull(requestId));
        row.setDetail(detail);
        accessLogRepository.save(row);
    }

    private UUID parseUuidOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
