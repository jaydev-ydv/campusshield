package edu.campusshield.controller;

import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.RequestIdFilter;
import edu.campusshield.security.VerifiedSubject;
import edu.campusshield.service.AccountService;
import edu.campusshield.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AccountService accountService;
    private final AuditService auditService;

    public AuthController(AccountService accountService, AuditService auditService) {
        this.accountService = accountService;
        this.auditService = auditService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            Authentication authentication,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        if (authentication == null) {
            throw ApiExceptions.unauthenticated(
                    "Sign in with Firebase first, then present the ID token here.",
                    "UNAUTHENTICATED",
                    Map.of("expected", "Authorization: Bearer <Firebase ID token>"));
        }

        VerifiedSubject subject;
        Object rawPrincipal = authentication.getPrincipal();
        if (rawPrincipal instanceof VerifiedSubject vs) {
            subject = vs;
        } else if (rawPrincipal instanceof AppPrincipal ap) {
            subject = new VerifiedSubject(ap.userId().toString(), ap.email(), true);
        } else {
            throw ApiExceptions.unauthenticated("No credential was presented.", "UNAUTHENTICATED");
        }

        String fallbackEmail = null;
        if (body != null && !body.isEmpty()) {
            for (String key : body.keySet()) {
                if (!"email".equals(key)) {
                    throw ApiExceptions.validationField(
                            "The request body failed validation.", key, "Unknown field.");
                }
            }
            Object rawEmail = body.get("email");
            if (rawEmail != null && !(rawEmail instanceof String)) {
                throw ApiExceptions.validationField(
                        "The request body failed validation.", "email", "Not a valid email.");
            }
            fallbackEmail = (String) rawEmail;
        }

        AccountService.ProvisionResult result = accountService.provision(subject, fallbackEmail);

        auditService.recordSuccess(
                result.created() ? "account.provision" : "account.provision_noop",
                "user",
                result.principal().userId().toString(),
                result.principal(),
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                null);

        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status)
                .body(ResponseSerializer.principal(result.principal(), result.created()));
    }

    @GetMapping("/me")
    public Map<String, Object> me(Authentication authentication) {
        AppPrincipal principal = requireAppPrincipal(authentication);
        return ResponseSerializer.principal(principal, null);
    }

    @PatchMapping("/me")
    public Map<String, Object> updateMe(
            Authentication authentication,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        AppPrincipal principal = requireAppPrincipal(authentication);

        if (body == null || !Set.of("display_name").containsAll(body.keySet())) {
            throw ApiExceptions.validation("Only 'display_name' may be updated.");
        }
        Object rawName = body.get("display_name");
        if (!(rawName instanceof String name) || name.isBlank() || name.length() > 120) {
            throw ApiExceptions.validationField(
                    "The request body failed validation.",
                    "display_name",
                    "Must be a non-blank string up to 120 characters.");
        }

        AppPrincipal updated = accountService.updateDisplayName(principal, name);
        auditService.recordSuccess(
                "account.update_profile",
                "user",
                updated.userId().toString(),
                updated,
                RequestIdFilter.currentRequestId(request),
                null,
                null,
                null);
        return ResponseSerializer.principal(updated, null);
    }

    public static AppPrincipal requireAppPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AppPrincipal ap) {
            return ap;
        }
        throw ApiExceptions.unauthenticated("Authentication is required for this endpoint.", "UNAUTHENTICATED");
    }

    public static AppPrincipal optionalAppPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AppPrincipal ap) {
            return ap;
        }
        return null;
    }
}
