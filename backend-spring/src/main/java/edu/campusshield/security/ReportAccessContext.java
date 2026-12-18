package edu.campusshield.security;

import edu.campusshield.domain.enums.UserRole;
import java.util.UUID;

public record ReportAccessContext(
        UUID reportId,
        UserRole routesToRole,
        boolean requiresConfidentiality,
        UUID reporterUserId,
        UUID assignedToUserId,
        boolean accessedViaToken,
        boolean isEmergency) {
}
