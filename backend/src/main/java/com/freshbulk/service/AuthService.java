package com.freshbulk.service;

import com.freshbulk.config.JwtProperties;
import com.freshbulk.config.MailConfig;
import com.freshbulk.dto.auth.CustomerRegisterRequest;
import com.freshbulk.dto.auth.DeliveryPartnerRegisterRequest;
import com.freshbulk.dto.auth.LoginRequest;
import com.freshbulk.dto.auth.LoginResponse;
import com.freshbulk.dto.auth.RefreshSessionResult;
import com.freshbulk.dto.auth.RegistrationResponse;
import com.freshbulk.dto.auth.SupplierRegisterRequest;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.exception.AccountNotApprovedException;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.security.CustomUserDetails;
import com.freshbulk.util.ClientRequestUtils;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int MAX_LOGIN_FAILURES_PER_KEY = 5;
    private static final int MAX_LOGIN_ATTEMPTS_PER_IP = 20;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final SupplierProfileRepository supplierProfileRepository;
    private final DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final RefreshTokenService refreshTokenService;
    private final AuthSessionService authSessionService;
    private final EmailVerificationService emailVerificationService;
    private final EmailNotificationService emailNotificationService;
    private final MailConfig mailConfig;
    private final AuthRateLimitService rateLimitService;
    private final SecurityAuditService auditService;
    private final NotificationService notificationService;

    @Transactional
    public RegistrationResponse registerCustomer(CustomerRegisterRequest req, HttpServletRequest request) {
        validatePasswordMatch(req.getPassword(), req.getConfirmPassword());
        String email = normalizeAndEnsureUniqueEmail(req.getEmail());

        User user = createPendingUser(req.getFullName(), email, req.getPhoneNumber(), req.getPassword());
        assignRole(user, RoleName.CUSTOMER);

        CustomerProfile profile = new CustomerProfile();
        profile.setUser(user);
        profile.setBusinessName(req.getBusinessName().trim());
        profile.setBusinessType(req.getBusinessType());
        profile.setGstNumber(normalizeOptional(req.getGstNumber()));
        profile.setContactPerson(req.getFullName().trim());
        profile.setBusinessPhone(req.getPhoneNumber().trim());
        profile.setCreditLimit(new BigDecimal("0.00"));
        profile.setVerificationStatus(VerificationStatus.PENDING);
        customerProfileRepository.save(profile);

        boolean dispatched = emailVerificationService.createAndSendVerification(user, request);

        notificationService.notifyUser(
                user,
                "Welcome to FreshBulk",
                "Please verify your email address to activate your customer account.",
                NotificationType.ACCOUNT_UPDATE,
                "USER",
                user.getId()
        );

        auditService.recordEvent(
                user,
                SecurityEventType.REGISTRATION_CUSTOMER,
                SecurityEventStatus.SUCCESS,
                request,
                "Customer registered with PENDING status awaiting email verification"
        );

        return RegistrationResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .role(RoleName.CUSTOMER)
                .accountStatus(user.getAccountStatus())
                .emailVerificationRequired(true)
                .adminApprovalRequired(false)
                .verificationEmailDispatched(dispatched)
                .build();
    }

    @Transactional
    public RegistrationResponse registerSupplier(SupplierRegisterRequest req, HttpServletRequest request) {
        validatePasswordMatch(req.getPassword(), req.getConfirmPassword());
        String email = normalizeAndEnsureUniqueEmail(req.getEmail());

        User user = createPendingUser(req.getFullName(), email, req.getPhoneNumber(), req.getPassword());
        assignRole(user, RoleName.SUPPLIER);

        SupplierProfile profile = new SupplierProfile();
        profile.setUser(user);
        profile.setSupplierName(req.getSupplierName().trim());
        profile.setFarmName(normalizeOptional(req.getFarmName()));
        profile.setBusinessRegistrationNumber(normalizeOptional(req.getBusinessRegistrationNumber()));
        profile.setGstNumber(normalizeOptional(req.getGstNumber()));
        profile.setDescription(req.getDescription().trim());
        profile.setVerificationStatus(VerificationStatus.PENDING);
        profile.setRating(new BigDecimal("0.00"));
        supplierProfileRepository.save(profile);

        boolean dispatched = emailVerificationService.createAndSendVerification(user, request);

        notificationService.notifyUser(
                user,
                "Supplier Application Received",
                "Verify your email address. Your supplier application will then be reviewed by an administrator.",
                NotificationType.ACCOUNT_UPDATE,
                "SUPPLIER_PROFILE",
                profile.getId()
        );
        notificationService.notifyAdmins(
                "New Supplier Application",
                "Supplier '" + profile.getSupplierName() + "' registered and requires verification review.",
                NotificationType.ACCOUNT_UPDATE,
                "SUPPLIER_PROFILE",
                profile.getId()
        );
        emailNotificationService.queueBusinessOwnerNotificationForSupplier(
                profile.getSupplierName(),
                user.getFullName(),
                profile.getId()
        );
        String bizEmail = mailConfig.getEffectiveBusinessNotificationEmail();
        userRoleRepository.findActiveUsersByRoleNames(List.of(RoleName.ADMIN, RoleName.SUPER_ADMIN))
                .stream()
                .filter(admin -> !admin.getEmail().equalsIgnoreCase(bizEmail))
                .forEach(admin -> emailNotificationService.queueSupplierRegistrationToAdmins(
                        admin,
                        profile.getSupplierName(),
                        user.getFullName(),
                        profile.getId()
                ));

        auditService.recordEvent(
                user,
                SecurityEventType.REGISTRATION_SUPPLIER,
                SecurityEventStatus.SUCCESS,
                request,
                "Supplier registered with PENDING verification"
        );

        return RegistrationResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .role(RoleName.SUPPLIER)
                .accountStatus(user.getAccountStatus())
                .emailVerificationRequired(true)
                .adminApprovalRequired(true)
                .verificationEmailDispatched(dispatched)
                .build();
    }

    @Transactional
    public RegistrationResponse registerDeliveryPartner(
            DeliveryPartnerRegisterRequest req,
            HttpServletRequest request
    ) {
        validatePasswordMatch(req.getPassword(), req.getConfirmPassword());
        String email = normalizeAndEnsureUniqueEmail(req.getEmail());

        User user = createPendingUser(req.getFullName(), email, req.getPhoneNumber(), req.getPassword());
        assignRole(user, RoleName.DELIVERY_PARTNER);

        DeliveryPartnerProfile profile = new DeliveryPartnerProfile();
        profile.setUser(user);
        profile.setVehicleType(req.getVehicleType().trim());
        profile.setVehicleNumber(req.getVehicleNumber().trim().toUpperCase(Locale.ROOT));
        profile.setAvailabilityStatus(AvailabilityStatus.OFFLINE);
        profile.setVerificationStatus(VerificationStatus.PENDING);
        deliveryPartnerProfileRepository.save(profile);

        boolean dispatched = emailVerificationService.createAndSendVerification(user, request);

        notificationService.notifyUser(
                user,
                "Delivery Partner Application Received",
                "Verify your email address. Your delivery partner account awaits administrator approval.",
                NotificationType.ACCOUNT_UPDATE,
                "DELIVERY_PARTNER_PROFILE",
                profile.getId()
        );
        notificationService.notifyAdmins(
                "New Delivery Partner Application",
                "Delivery partner '" + user.getFullName() + "' registered and requires verification review.",
                NotificationType.ACCOUNT_UPDATE,
                "DELIVERY_PARTNER_PROFILE",
                profile.getId()
        );
        emailNotificationService.queueBusinessOwnerNotificationForDeliveryPartner(
                user.getFullName(),
                profile.getVehicleType(),
                profile.getId()
        );
        String bizEmail = mailConfig.getEffectiveBusinessNotificationEmail();
        userRoleRepository.findActiveUsersByRoleNames(List.of(RoleName.ADMIN, RoleName.SUPER_ADMIN))
                .stream()
                .filter(admin -> !admin.getEmail().equalsIgnoreCase(bizEmail))
                .forEach(admin -> emailNotificationService.queueDeliveryRegistrationToAdmins(
                        admin,
                        user.getFullName(),
                        profile.getVehicleType(),
                        profile.getId()
                ));

        auditService.recordEvent(
                user,
                SecurityEventType.REGISTRATION_DELIVERY_PARTNER,
                SecurityEventStatus.SUCCESS,
                request,
                "Delivery partner registered with PENDING verification"
        );

        return RegistrationResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .role(RoleName.DELIVERY_PARTNER)
                .accountStatus(user.getAccountStatus())
                .emailVerificationRequired(true)
                .adminApprovalRequired(true)
                .verificationEmailDispatched(dispatched)
                .build();
    }

    @Transactional
    public RefreshSessionResult login(LoginRequest req, HttpServletRequest request) {
        String email = req.getEmail().trim().toLowerCase(Locale.ROOT);
        String clientIp = ClientRequestUtils.extractClientIp(request);
        String userRateKey = "LOGIN:" + TokenHashUtils.sha256Hex(email + ":" + clientIp);
        String ipRateKey = "LOGIN_IP:" + TokenHashUtils.sha256Hex(clientIp);

        rateLimitService.assertNotBlocked(userRateKey);
        rateLimitService.assertNotBlocked(ipRateKey);

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, req.getPassword())
            );
        } catch (AuthenticationException ex) {
            User maybeUser = userRepository.findByEmail(email).orElse(null);
            auditService.recordEventInNewTransaction(
                    maybeUser,
                    SecurityEventType.LOGIN_FAILURE,
                    SecurityEventStatus.FAILURE,
                    request,
                    "Invalid login credentials"
            );
            rateLimitService.recordAttemptAndCheckLimit(
                    userRateKey, MAX_LOGIN_FAILURES_PER_KEY, Duration.ofMinutes(15), Duration.ofMinutes(15));
            rateLimitService.recordAttemptAndCheckLimit(
                    ipRateKey, MAX_LOGIN_ATTEMPTS_PER_IP, Duration.ofMinutes(15), Duration.ofMinutes(15));
            throw ex;
        }

        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        User user = userRepository.findByIdWithRoles(principal.getId())
                .orElseThrow(() -> new DisabledException("Account is unavailable"));

        // Post-BCrypt status, verification, and approval checks (no unauthenticated enumeration)
        if (user.getAccountStatus() == AccountStatus.SUSPENDED) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.LOGIN_FAILURE,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked login attempt for accountStatus=SUSPENDED"
            );
            throw new AccountNotApprovedException(
                    "Your account is currently suspended. Please contact support.",
                    "ACCOUNT_SUSPENDED",
                    null,
                    null
            );
        }

        if (user.getAccountStatus() == AccountStatus.BLOCKED) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.LOGIN_FAILURE,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked login attempt for accountStatus=BLOCKED"
            );
            throw new AccountNotApprovedException(
                    "Your account is currently blocked. Please contact support.",
                    "ACCOUNT_DISABLED",
                    null,
                    null
            );
        }

        if (!user.isEmailVerified()) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.LOGIN_FAILURE,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Login blocked: email not verified"
            );
            throw new AccountNotApprovedException(
                    "Please verify your email address before signing in.",
                    "EMAIL_NOT_VERIFIED",
                    null,
                    null
            );
        }

        List<RoleName> roles = DtoMapper.extractSortedRoles(user);
        validateBusinessApprovals(user, roles, request);

        if (user.getAccountStatus() == AccountStatus.INACTIVE) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.LOGIN_FAILURE,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Blocked login attempt for accountStatus=INACTIVE"
            );
            throw new AccountNotApprovedException(
                    "Your account is currently disabled or inactive. Please contact support.",
                    "ACCOUNT_DISABLED",
                    null,
                    null
            );
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.LOGIN_FAILURE,
                    SecurityEventStatus.BLOCKED,
                    request,
                    "Login blocked: accountStatus=" + user.getAccountStatus()
            );
            throw new AccountNotApprovedException(
                    "Your account is awaiting administrator activation.",
                    "ACCOUNT_PENDING_APPROVAL",
                    null,
                    null
            );
        }

        rateLimitService.clearLimit(userRateKey);
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        String tabInstanceId = StringUtils.hasText(req.getClientInstanceId())
                ? req.getClientInstanceId().trim()
                : request.getHeader("X-Tab-Instance-Id");

        AuthSessionService.CreatedSession createdSession = authSessionService.createSession(user, tabInstanceId, request);
        String sessionId = createdSession.session().getSessionIdentifier();
        String accessToken = jwtService.generateAccessToken(user.getId(), sessionId, Set.copyOf(roles));
        var permissions = authSessionService.resolveSortedPermissions(user, roles);

        auditService.recordEvent(
                user,
                SecurityEventType.LOGIN_SUCCESS,
                SecurityEventStatus.SUCCESS,
                request,
                "Successful login (session " + (sessionId.length() > 8 ? sessionId.substring(0, 8) : sessionId) + "...)"
        );

        emailNotificationService.queueLoginAlertIfAllowed(
                user,
                sessionId,
                createdSession.session().getBrowserLabel(),
                createdSession.session().getDeviceSummary(),
                mailConfig.isLoginAlertEnabled()
        );

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(jwtProperties.getAccessExpirationSeconds())
                .sessionId(sessionId)
                .user(DtoMapper.toAuthUserDto(user, roles, permissions))
                .build();

        return new RefreshSessionResult(response, createdSession.rawRefreshToken());
    }

    private void validateBusinessApprovals(User user, List<RoleName> roles, HttpServletRequest request) {
        if (roles.contains(RoleName.SUPPLIER)) {
            SupplierProfile sp = supplierProfileRepository.findByUserId(user.getId()).orElse(null);
            if (sp == null || sp.getVerificationStatus() != VerificationStatus.APPROVED) {
                VerificationStatus status = sp != null ? sp.getVerificationStatus() : VerificationStatus.PENDING;
                String reason = sp != null ? sp.getRejectionReason() : null;
                auditService.recordEventInNewTransaction(user, SecurityEventType.LOGIN_FAILURE, SecurityEventStatus.BLOCKED,
                        request, "Supplier login blocked: verificationStatus=" + status);
                throw buildBusinessApprovalException("supplier", status, reason);
            }
        }

        if (roles.contains(RoleName.DELIVERY_PARTNER)) {
            DeliveryPartnerProfile dp = deliveryPartnerProfileRepository.findByUserId(user.getId()).orElse(null);
            if (dp == null || dp.getVerificationStatus() != VerificationStatus.APPROVED) {
                VerificationStatus status = dp != null ? dp.getVerificationStatus() : VerificationStatus.PENDING;
                String reason = dp != null ? dp.getRejectionReason() : null;
                auditService.recordEventInNewTransaction(user, SecurityEventType.LOGIN_FAILURE, SecurityEventStatus.BLOCKED,
                        request, "Delivery partner login blocked: verificationStatus=" + status);
                throw buildBusinessApprovalException("delivery partner", status, reason);
            }
        }
    }

    private AccountNotApprovedException buildBusinessApprovalException(
            String roleLabel,
            VerificationStatus status,
            String reason
    ) {
        if (status == VerificationStatus.REJECTED) {
            return new AccountNotApprovedException(
                    "Your " + roleLabel + " application was rejected.",
                    "ACCOUNT_REJECTED",
                    status,
                    reason
            );
        }
        if (status == VerificationStatus.SUSPENDED) {
            return new AccountNotApprovedException(
                    "Your " + roleLabel + " profile has been suspended. Please contact support.",
                    "ACCOUNT_SUSPENDED",
                    status,
                    reason
            );
        }
        return new AccountNotApprovedException(
                "Your " + roleLabel + " account is awaiting administrator approval.",
                "ACCOUNT_PENDING_APPROVAL",
                status,
                reason
        );
    }

    private User createPendingUser(String fullName, String email, String phone, String rawPassword) {
        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(email);
        user.setPhoneNumber(phone.trim());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setAccountStatus(AccountStatus.PENDING);
        user.setEmailVerified(false);
        user.setPhoneVerified(false);
        user.setPasswordChangeRequired(false);
        return userRepository.save(user);
    }

    private void assignRole(User user, RoleName roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Required role " + roleName + " is missing"));
        userRoleRepository.save(new UserRole(user, role));
    }

    private String normalizeAndEnsureUniqueEmail(String rawEmail) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with this email address already exists");
        }
        return email;
    }

    private void validatePasswordMatch(String password, String confirmPassword) {
        if (!password.equals(confirmPassword)) {
            throw new BadRequestException("Password and confirm password do not match");
        }
    }

    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
