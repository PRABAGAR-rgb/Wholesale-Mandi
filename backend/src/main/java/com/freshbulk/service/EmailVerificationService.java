package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import com.freshbulk.entity.EmailVerificationToken;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.InvalidTokenException;
import com.freshbulk.exception.RateLimitExceededException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.EmailVerificationTokenRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.ClientRequestUtils;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final int MAX_RESENDS_PER_WINDOW = 5;
    private static final int MAX_VERIFY_ATTEMPTS_PER_IP = 20;

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final OtpService otpService;
    private final EmailNotificationService emailNotificationService;
    private final MailConfig mailConfig;
    private final AuthRateLimitService rateLimitService;
    private final SecurityAuditService auditService;
    private final NotificationService notificationService;

    @Transactional
    public boolean createAndSendVerification(User user, HttpServletRequest request) {
        Instant now = Instant.now();
        tokenRepository.invalidateAllActiveForUser(user.getId(), now);

        int expiryMinutes = Math.max(1, mailConfig.getVerificationOtpExpiryMinutes());
        Instant expiresAt = now.plus(expiryMinutes, ChronoUnit.MINUTES);

        String otp = otpService.generateNumericOtp();
        String rawToken = TokenHashUtils.generateOpaqueToken(32);

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
        token.setOtpDigest(otpService.computeOtpDigest(OtpService.PURPOSE_EMAIL_VERIFICATION, user.getEmail(), otp));
        token.setAttemptCount(0);
        token.setExpiresAt(expiresAt);
        tokenRepository.save(token);

        emailNotificationService.queueEmailVerificationOtp(user, otp, rawToken, expiryMinutes, expiresAt);

        boolean mailEnabled = mailConfig.isEnabled();
        auditService.recordEvent(
                user,
                SecurityEventType.EMAIL_VERIFICATION_SENT,
                mailEnabled ? SecurityEventStatus.SUCCESS : SecurityEventStatus.FAILURE,
                request,
                mailEnabled ? "Verification OTP email queued" : "Verification OTP created; SMTP disabled (MAIL_ENABLED=false)"
        );
        return mailEnabled;
    }

    public record VerificationResult(
            AccountStatus accountStatus,
            boolean emailVerified,
            boolean alreadyVerified,
            boolean requiresAdminApproval,
            Instant emailVerifiedAt,
            String message
    ) {}

    @Transactional
    public AccountStatus verifyEmailOtp(String rawEmail, String rawOtp, HttpServletRequest request) {
        return verifyEmailOtpWithResult(rawEmail, rawOtp, request).accountStatus();
    }

    @Transactional(noRollbackFor = InvalidTokenException.class)
    public VerificationResult verifyEmailOtpWithResult(String rawEmail, String rawOtp, HttpServletRequest request) {
        if (!StringUtils.hasText(rawEmail) || !StringUtils.hasText(rawOtp)) {
            throw new InvalidTokenException("Email and 6-digit OTP are required");
        }
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        String clientIp = ClientRequestUtils.extractClientIp(request);
        rateLimitService.recordAttemptAndCheckLimit(
                "EMAIL_OTP_IP:" + TokenHashUtils.sha256Hex(clientIp),
                MAX_VERIFY_ATTEMPTS_PER_IP,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );
        rateLimitService.recordAttemptAndCheckLimit(
                "EMAIL_OTP_USER:" + TokenHashUtils.sha256Hex(email),
                10,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );

        User user = userRepository.findByEmailWithRoles(email)
                .orElseThrow(() -> new InvalidTokenException("Invalid or expired verification code"));

        if (user.isEmailVerified()) {
            rateLimitService.clearLimit("EMAIL_OTP_USER:" + TokenHashUtils.sha256Hex(email));
            throw new InvalidTokenException(
                    "Email address is already verified or OTP has already been consumed. Please sign in to continue.");
        }

        EmailVerificationToken challenge = tokenRepository.findLatestActiveWithLockByUserId(user.getId())
                .orElseThrow(() -> new InvalidTokenException("No active verification challenge found. Please request a new OTP."));

        Instant now = Instant.now();
        if (challenge.getExpiresAt().isBefore(now)) {
            challenge.setInvalidatedAt(now);
            tokenRepository.save(challenge);
            throw new InvalidTokenException("Verification OTP has expired. Please request a new code.");
        }

        int maxAttempts = Math.max(1, mailConfig.getOtpMaxAttempts());
        if (challenge.getAttemptCount() >= maxAttempts) {
            challenge.setInvalidatedAt(now);
            tokenRepository.save(challenge);
            throw new InvalidTokenException("Maximum verification attempts exceeded. Please request a new OTP.");
        }

        if (!otpService.matchesOtp(OtpService.PURPOSE_EMAIL_VERIFICATION, email, rawOtp.trim(), challenge.getOtpDigest())) {
            int nextAttempts = challenge.getAttemptCount() + 1;
            challenge.setAttemptCount(nextAttempts);
            if (nextAttempts >= maxAttempts) {
                challenge.setInvalidatedAt(now);
            }
            tokenRepository.save(challenge);
            throw new InvalidTokenException(nextAttempts >= maxAttempts
                    ? "Incorrect OTP. Maximum attempts reached; please request a new OTP."
                    : "Incorrect verification OTP. Remaining attempts: " + (maxAttempts - nextAttempts));
        }

        challenge.setVerifiedAt(now);
        challenge.setOtpDigest(null);
        tokenRepository.save(challenge);
        tokenRepository.invalidateAllActiveForUser(user.getId(), now);
        rateLimitService.clearLimit("EMAIL_OTP_USER:" + TokenHashUtils.sha256Hex(email));

        return completeVerification(user, now, request);
    }

    @Transactional
    public AccountStatus verifyEmail(String rawToken, HttpServletRequest request) {
        return verifyEmailWithResult(rawToken, request).accountStatus();
    }

    @Transactional
    public VerificationResult verifyEmailWithResult(String rawToken, HttpServletRequest request) {
        if (!StringUtils.hasText(rawToken)) {
            throw new InvalidTokenException("Verification token is required");
        }
        String hash = TokenHashUtils.sha256Hex(rawToken.trim());
        EmailVerificationToken token = tokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new InvalidTokenException("Invalid email verification token"));

        User user = userRepository.findByIdWithRoles(token.getUser().getId())
                .orElseThrow(() -> new InvalidTokenException("Account not found"));

        if (user.isEmailVerified() || token.getVerifiedAt() != null) {
            List<RoleName> roles = DtoMapper.extractSortedRoles(user);
            boolean requiresApproval = roles.contains(RoleName.SUPPLIER) || roles.contains(RoleName.DELIVERY_PARTNER);
            if (!user.isEmailVerified() && token.getVerifiedAt() != null) {
                return completeVerification(user, token.getVerifiedAt(), request);
            }
            return new VerificationResult(
                    user.getAccountStatus(),
                    true,
                    true,
                    requiresApproval,
                    user.getEmailVerifiedAt(),
                    "Your email address is already verified. Please sign in to continue."
            );
        }

        Instant now = Instant.now();
        if (token.getInvalidatedAt() != null) {
            throw new InvalidTokenException("Email verification token has been superseded");
        }
        if (token.getExpiresAt().isBefore(now)) {
            throw new InvalidTokenException("Email verification token has expired");
        }

        token.setVerifiedAt(now);
        token.setOtpDigest(null);
        tokenRepository.save(token);
        tokenRepository.invalidateAllActiveForUser(user.getId(), now);

        return completeVerification(user, now, request);
    }

    @Transactional
    public void resendVerification(String rawEmail, HttpServletRequest request) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        String clientIp = ClientRequestUtils.extractClientIp(request);

        rateLimitService.recordAttemptAndCheckLimit(
                "RESEND_VERIF_IP:" + TokenHashUtils.sha256Hex(clientIp),
                15,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );
        rateLimitService.recordAttemptAndCheckLimit(
                "RESEND_VERIF:" + TokenHashUtils.sha256Hex(email),
                MAX_RESENDS_PER_WINDOW,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null
                || user.isEmailVerified()
                || user.getAccountStatus() == AccountStatus.SUSPENDED
                || user.getAccountStatus() == AccountStatus.BLOCKED
                || user.getAccountStatus() == AccountStatus.INACTIVE) {
            return;
        }

        int cooldownSeconds = Math.max(10, mailConfig.getOtpResendCooldownSeconds());
        tokenRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId()).ifPresent(latest -> {
            if (latest.getCreatedAt() != null
                    && latest.getCreatedAt().plusSeconds(cooldownSeconds).isAfter(Instant.now())) {
                throw new RateLimitExceededException(
                        "Please wait " + cooldownSeconds + " seconds before requesting another verification OTP.");
            }
        });

        createAndSendVerification(user, request);
    }

    private VerificationResult completeVerification(User loadedUser, Instant now, HttpServletRequest request) {
        User user = userRepository.findByIdWithRoles(loadedUser.getId())
                .orElseThrow(() -> new InvalidTokenException("Account not found"));

        user.setEmailVerified(true);
        if (user.getEmailVerifiedAt() == null) {
            user.setEmailVerifiedAt(now);
        }
        List<RoleName> roles = DtoMapper.extractSortedRoles(user);
        boolean requiresAdminApproval = roles.contains(RoleName.SUPPLIER) || roles.contains(RoleName.DELIVERY_PARTNER);

        if (!requiresAdminApproval && user.getAccountStatus() == AccountStatus.PENDING) {
            user.setAccountStatus(AccountStatus.ACTIVE);
        }
        user = userRepository.save(user);

        notificationService.notifyUser(
                user,
                "Email Verified",
                requiresAdminApproval
                        ? "Your email is verified. Your account is pending administrator approval."
                        : "Your email is verified and your FreshBulk account is now active.",
                NotificationType.ACCOUNT_UPDATE,
                "USER",
                user.getId()
        );

        emailNotificationService.queueWelcomeEmail(user, requiresAdminApproval);

        auditService.recordEvent(
                user,
                SecurityEventType.EMAIL_VERIFIED,
                SecurityEventStatus.SUCCESS,
                request,
                "Email verified; accountStatus=" + user.getAccountStatus()
        );

        return new VerificationResult(
                user.getAccountStatus(),
                true,
                false,
                requiresAdminApproval,
                user.getEmailVerifiedAt(),
                requiresAdminApproval
                        ? "Email verified successfully. Your account is awaiting administrator approval."
                        : "Email verified successfully."
        );
    }
}
