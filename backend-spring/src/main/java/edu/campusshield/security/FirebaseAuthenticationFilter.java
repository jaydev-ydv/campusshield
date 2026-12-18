package edu.campusshield.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import edu.campusshield.config.CampusShieldProperties;
import edu.campusshield.domain.entity.AppUserEntity;
import edu.campusshield.exception.ApiException;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class FirebaseAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(FirebaseAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "bearer ";
    private static final String REGISTER_PATH = "/api/v1/auth/register";

    private final FirebaseAuth firebaseAuth;
    private final AppUserRepository appUserRepository;
    private final CampusShieldProperties properties;
    private final ObjectMapper objectMapper;

    public FirebaseAuthenticationFilter(
            FirebaseAuth firebaseAuth,
            AppUserRepository appUserRepository,
            CampusShieldProperties properties,
            ObjectMapper objectMapper) {
        this.firebaseAuth = firebaseAuth;
        this.appUserRepository = appUserRepository;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String rawHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (rawHeader != null && !rawHeader.isBlank()) {
                String token = extractBearerToken(rawHeader);
                VerifiedSubject subject = verifyToken(token);

                if ("POST".equalsIgnoreCase(request.getMethod())
                        && REGISTER_PATH.equals(request.getRequestURI())) {
                    var auth = new UsernamePasswordAuthenticationToken(
                            subject,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_PRE_REGISTER")));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } else {
                    AppUserEntity user = appUserRepository.findByFirebaseUid(subject.uid())
                            .orElseThrow(() -> ApiExceptions.unauthenticated(
                                    "No account exists for these credentials.", "UNAUTHENTICATED"));
                    if (!user.isActive()) {
                        throw ApiExceptions.unauthenticated(
                                "This account is deactivated.", "UNAUTHENTICATED");
                    }
                    // Role comes strictly from identity.app_user, never from Firebase token claims.
                    AppPrincipal principal = new AppPrincipal(
                            user.getUserId(),
                            user.getRole(),
                            user.getInstitutionalEmail(),
                            user.isActive(),
                            user.getDisplayName());
                    var auth = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
            filterChain.doFilter(request, response);
        } catch (ApiException ex) {
            SecurityContextHolder.clearContext();
            writeErrorResponse(request, response, ex);
        }
    }

    private String extractBearerToken(String rawHeader) {
        String trimmed = rawHeader.trim();
        if (!trimmed.toLowerCase().startsWith(BEARER_PREFIX)) {
            throw ApiExceptions.unauthenticated(
                    "Authorization header must use the Bearer scheme.",
                    "MALFORMED_AUTHORIZATION",
                    Map.of("expected", "Authorization: Bearer <Firebase ID token>"));
        }
        String token = trimmed.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw ApiExceptions.unauthenticated(
                    "Authorization header carries no token.",
                    "MALFORMED_AUTHORIZATION");
        }
        if (token.contains(" ")) {
            throw ApiExceptions.unauthenticated(
                    "Malformed bearer token.",
                    "MALFORMED_AUTHORIZATION");
        }
        return token;
    }

    private VerifiedSubject verifyToken(String token) {
        try {
            FirebaseToken decoded = firebaseAuth.verifyIdToken(
                    token, properties.getFirebase().isCheckRevoked());
            String uid = decoded.getUid();
            if (uid == null || uid.isBlank()) {
                throw ApiExceptions.unauthenticated(
                        "The ID token carries no subject.", "TOKEN_INVALID");
            }
            return new VerifiedSubject(uid, decoded.getEmail(), decoded.isEmailVerified());
        } catch (FirebaseAuthException ex) {
            AuthErrorCode errorCode = ex.getAuthErrorCode();
            if (errorCode == AuthErrorCode.EXPIRED_ID_TOKEN) {
                throw ApiExceptions.unauthenticated(
                        "The ID token has expired. Refresh it and retry.", "TOKEN_EXPIRED");
            }
            if (errorCode == AuthErrorCode.REVOKED_ID_TOKEN) {
                throw ApiExceptions.unauthenticated(
                        "The ID token has been revoked. Sign in again.", "TOKEN_REVOKED");
            }
            if (errorCode == AuthErrorCode.USER_DISABLED) {
                throw ApiExceptions.unauthenticated(
                        "This account has been disabled.", "ACCOUNT_DISABLED");
            }
            if (errorCode == AuthErrorCode.CERTIFICATE_FETCH_FAILED) {
                log.error("Could not fetch Firebase signing certificates: {}", ex.getMessage());
                throw ApiExceptions.serviceUnavailable(
                        "Cannot verify credentials right now. Please retry shortly.");
            }
            log.info("Rejected invalid Firebase ID token: {}", errorCode);
            throw ApiExceptions.unauthenticated("The ID token is invalid.", "TOKEN_INVALID");
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.unauthenticated("The ID token is invalid.", "TOKEN_INVALID");
        }
    }

    private void writeErrorResponse(
            HttpServletRequest request,
            HttpServletResponse response,
            ApiException ex) throws IOException {
        response.setStatus(ex.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", ex.getCode());
        error.put("message", ex.getMessage());
        error.put("request_id", RequestIdFilter.currentRequestId(request));
        if (!ex.getDetails().isEmpty()) {
            error.put("details", ex.getDetails());
        }
        objectMapper.writeValue(response.getOutputStream(), Map.of("error", error));
    }
}
