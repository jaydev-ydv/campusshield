package edu.campusshield.security;

import edu.campusshield.domain.enums.UserRole;

public final class AuthorizationPolicy {

    private AuthorizationPolicy() {}

    public static boolean isReporter(AppPrincipal principal, ReportAccessContext ctx) {
        return principal != null
                && ctx.reporterUserId() != null
                && principal.userId().equals(ctx.reporterUserId());
    }

    public static boolean canCreateReport(AppPrincipal principal) {
        return principal != null && principal.isActive();
    }

    public static boolean canViewReport(AppPrincipal principal, ReportAccessContext ctx) {
        if (ctx.accessedViaToken()) {
            return true;
        }
        if (principal == null) {
            return false;
        }
        if (isReporter(principal, ctx)) {
            return true;
        }
        if (principal.role() == UserRole.STUDENT) {
            return false;
        }
        if (ctx.assignedToUserId() != null && principal.userId().equals(ctx.assignedToUserId())) {
            return true;
        }
        if (principal.role() == UserRole.ADMIN) {
            return true;
        }
        if (ctx.isEmergency()
                && (principal.role() == UserRole.SECURITY || principal.role() == UserRole.ICC)) {
            return true;
        }
        return ctx.routesToRole() != null && principal.role() == ctx.routesToRole();
    }

    public static boolean canViewNarrative(AppPrincipal principal, ReportAccessContext ctx) {
        if (ctx.accessedViaToken()) {
            return true;
        }
        if (principal == null) {
            return false;
        }
        if (isReporter(principal, ctx)) {
            return true;
        }
        if (principal.role() == UserRole.STUDENT || principal.role() == UserRole.ADMIN) {
            return false;
        }
        if (ctx.assignedToUserId() != null && principal.userId().equals(ctx.assignedToUserId())) {
            return true;
        }
        if (ctx.requiresConfidentiality()) {
            return principal.role() == UserRole.ICC;
        }
        if (ctx.isEmergency()
                && (principal.role() == UserRole.SECURITY || principal.role() == UserRole.ICC)) {
            return true;
        }
        return ctx.routesToRole() != null && principal.role() == ctx.routesToRole();
    }

    public static boolean canManageCase(AppPrincipal principal, ReportAccessContext ctx) {
        if (principal == null) {
            return false;
        }
        if (principal.role() == UserRole.ADMIN || principal.role() == UserRole.STUDENT) {
            return false;
        }
        if (ctx.assignedToUserId() != null && principal.userId().equals(ctx.assignedToUserId())) {
            return true;
        }
        if (ctx.isEmergency()
                && (principal.role() == UserRole.SECURITY || principal.role() == UserRole.ICC)) {
            return true;
        }
        return ctx.routesToRole() != null && principal.role() == ctx.routesToRole();
    }

    public static boolean canAttachEvidence(AppPrincipal principal, ReportAccessContext ctx) {
        return isReporter(principal, ctx);
    }
}
