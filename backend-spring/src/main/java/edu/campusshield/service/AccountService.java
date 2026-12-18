package edu.campusshield.service;

import edu.campusshield.domain.entity.AppUserEntity;
import edu.campusshield.domain.enums.UserRole;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.repository.AppUserRepository;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.security.VerifiedSubject;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final UserRole SELF_PROVISIONED_ROLE = UserRole.STUDENT;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final AppUserRepository appUserRepository;

    public AccountService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    public record ProvisionResult(AppPrincipal principal, boolean created) {}

    @Transactional
    public ProvisionResult provision(VerifiedSubject subject, String fallbackEmail) {
        Optional<AppUserEntity> existingOpt = appUserRepository.findByFirebaseUid(subject.uid());
        if (existingOpt.isPresent()) {
            AppUserEntity existing = existingOpt.get();
            if (!existing.isActive()) {
                throw ApiExceptions.conflict("This account is deactivated.");
            }
            return new ProvisionResult(toPrincipal(existing), false);
        }

        String email = (subject.email() != null && !subject.email().isBlank())
                ? subject.email()
                : fallbackEmail;
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw ApiExceptions.validationField(
                    "A valid email address is required to create an account.",
                    "email",
                    "Missing or malformed.");
        }

        if (appUserRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw ApiExceptions.conflict("An account already exists for this email address.");
        }

        AppUserEntity user = new AppUserEntity();
        user.setFirebaseUid(subject.uid());
        user.setRole(SELF_PROVISIONED_ROLE);
        user.setInstitutionalEmail(email);
        user.setDisplayName(null); // Students have no display_name by DB CHECK constraint
        user.setActive(true);
        user = appUserRepository.saveAndFlush(user);

        log.info("Provisioned a new {} account", SELF_PROVISIONED_ROLE.pgValue());
        return new ProvisionResult(toPrincipal(user), true);
    }

    @Transactional
    public AppPrincipal updateDisplayName(AppPrincipal principal, String displayName) {
        if (principal.role() == UserRole.STUDENT) {
            throw ApiExceptions.forbidden(
                    "Student accounts do not have a display name. Reports and profiles stay unnamed by design.");
        }
        AppUserEntity user = appUserRepository.findById(principal.userId())
                .orElseThrow(() -> ApiExceptions.forbidden("Account not found."));
        user.setDisplayName(displayName.trim());
        user = appUserRepository.saveAndFlush(user);
        return toPrincipal(user);
    }

    private AppPrincipal toPrincipal(AppUserEntity user) {
        return new AppPrincipal(
                user.getUserId(),
                user.getRole(),
                user.getInstitutionalEmail(),
                user.isActive(),
                user.getDisplayName());
    }
}
