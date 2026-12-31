package com.freshbulk.initializer;

import com.freshbulk.entity.Role;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.service.SecurityAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Secure, idempotent Super Admin bootstrap initializer.
 *
 * <p>Executes only when {@code SUPER_ADMIN_BOOTSTRAP_ENABLED=true}, requires explicit
 * environment-supplied email and strong password, creates the initial Super Admin only if
 * none exists, forces password change after initial login, and never resets an existing account.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminInitializer implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityAuditService auditService;

    @Value("${app.super-admin.bootstrap-enabled:false}")
    private boolean bootstrapEnabled;

    @Value("${app.super-admin.name:FreshBulk Super Admin}")
    private String superAdminName;

    @Value("${app.super-admin.email:}")
    private String superAdminEmail;

    @Value("${app.super-admin.password:}")
    private String superAdminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!bootstrapEnabled) {
            return;
        }

        Role superAdminRole = roleRepository.findWithLockByName(RoleName.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role must exist before bootstrap"));

        if (userRoleRepository.existsByRoleName(RoleName.SUPER_ADMIN)) {
            log.info("Super Admin bootstrap skipped: an active or existing SUPER_ADMIN already exists.");
            return;
        }

        if (!StringUtils.hasText(superAdminEmail) || !StringUtils.hasText(superAdminPassword)) {
            throw new IllegalStateException(
                    "SUPER_ADMIN_BOOTSTRAP_ENABLED=true requires SUPER_ADMIN_EMAIL and SUPER_ADMIN_PASSWORD");
        }
        if (superAdminPassword.length() < 12) {
            throw new IllegalStateException(
                    "SUPER_ADMIN_PASSWORD must be at least 12 characters long");
        }

        String normalizedEmail = superAdminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException(
                    "Cannot bootstrap Super Admin: email already belongs to an existing account");
        }

        User superAdmin = new User();
        superAdmin.setFullName(StringUtils.hasText(superAdminName) ? superAdminName.trim() : "FreshBulk Super Admin");
        superAdmin.setEmail(normalizedEmail);
        superAdmin.setPhoneNumber("+910000000000");
        superAdmin.setPasswordHash(passwordEncoder.encode(superAdminPassword));
        superAdmin.setAccountStatus(AccountStatus.ACTIVE);
        superAdmin.setEmailVerified(true);
        superAdmin.setEmailVerifiedAt(java.time.Instant.now());
        superAdmin.setPhoneVerified(false);
        superAdmin.setPasswordChangeRequired(true);
        superAdmin = userRepository.save(superAdmin);

        userRoleRepository.save(new UserRole(superAdmin, superAdminRole));

        auditService.recordEvent(
                superAdmin,
                SecurityEventType.SUPER_ADMIN_INITIALIZED,
                SecurityEventStatus.SUCCESS,
                null,
                "Initial Super Admin account created via bootstrap; password change required on first login"
        );

        log.warn("Initial SUPER_ADMIN account created for {}. Set SUPER_ADMIN_BOOTSTRAP_ENABLED=false now and change password on first login.",
                normalizedEmail);
    }
}
