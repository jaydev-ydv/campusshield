package edu.campusshield.security;

import edu.campusshield.domain.enums.UserRole;
import java.util.UUID;

public record AppPrincipal(
        UUID userId,
        UserRole role,
        String email,
        boolean isActive,
        String displayName) {

    public boolean isStudent() {
        return role == UserRole.STUDENT;
    }

    public boolean isAuthority() {
        return role != UserRole.STUDENT;
    }
}
