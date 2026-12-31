package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import com.freshbulk.dto.auth.ChangePasswordRequest;
import com.freshbulk.dto.auth.ResetPasswordRequest;
import com.freshbulk.dto.email.AcceptInvitationRequest;
import com.freshbulk.entity.PasswordResetToken;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.InvalidTokenException;
import com.freshbulk.exception.RateLimitExceededException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.DtoMapper;
import com.freshbulk.repository.PasswordResetTokenRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.ClientRequestUtils;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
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
public class PasswordResetService {

    private static final String PURPOSE_PASSWORD_RESET = "PASSWORD_RESET";
    private static final String PURPOSE_ADMIN_INVITATION = "ADMIN_INVITATION";
    private static final long RESET_AUTHORIZATION_TTL_MINUTES = 15L;
    private static final long ADMIN_ACTIVATION_TTL_HOURS = 24L;
    private static final int MAX_RESET_REQUESTS_PER_WINDOW = 5;

    private final PasswordResetTokenRepository resetTokenRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final OtpService otpService;
    private final EmailNotificationService emailNotificationService;
    private final MailConfig mailConfig;
    private final AuthRateLimitService rateLimitService;
    private final SecurityAuditService auditService;
    private final NotificationService notificationService;

    @Transactional
    public void requestPasswordReset(String rawEmail, HttpServletRequest request) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        String clientIp = ClientRequestUtils.extractClientIp(request);

        rateLimitService.recordAttemptAndCheckLimit(
                "FORGOT_PWD_IP:" + TokenHashUtils.sha256Hex(clientIp),
                15,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );
        rateLimitService.recordAttemptAndCheckLimit(
                "FORGOT_PWD:" + TokenHashUtils.sha256Hex(email),
                MAX_RESET_REQUESTS_PER_WINDOW,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null
                || user.getAccountStatus() == AccountStatus.SUSPENDED
                || user.getAccountStatus() == AccountStatus.BLOCKED) {
            return;
        }

        int cooldownSeconds = Math.max(10, mailConfig.getOtpResendCooldownSeconds());
        resetTokenRepository.findTopByUserIdAndPurposeOrderByCreatedAtDesc(user.getId(), PURPOSE_PASSWORD_RESET)
                .ifPresent(latest -> {
                    if (latest.getCreatedAt() != null
                            && latest.getUsedAt() == null
                            && latest.getInvalidatedAt() == null
                            && latest.getCreatedAt().plusSeconds(cooldownSeconds).isAfter(Instant.now())) {
                        throw new RateLimitExceededException(
                                "Please wait " + cooldownSeconds + " seconds before requesting another reset OTP.");
                    }
                });

        Instant now = Instant.now();
        resetTokenRepository.invalidateAllActiveForUser(user.getId(), now);

        int expiryMinutes = Math.max(1, mailConfig.getPasswordResetOtpExpiryMinutes());
        Instant expiresAt = now.plus(expiryMinutes, ChronoUnit.MINUTES);
        String otp = otpService.generateNumericOtp();
        String internalChallengeToken = TokenHashUtils.generateOpaqueToken(32);

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(TokenHashUtils.sha256Hex(internalChallengeToken));
        token.setOtpDigest(otpService.computeOtpDigest(OtpService.PURPOSE_PASSWORD_RESET, email, otp));
        token.setAttemptCount(0);
        token.setPurpose(PURPOSE_PASSWORD_RESET);
        token.setExpiresAt(expiresAt);
        resetTokenRepository.save(token);

        emailNotificationService.queuePasswordResetOtp(user, otp, expiryMinutes, expiresAt);

        auditService.recordEvent(
                user,
                SecurityEventType.PASSWORD_RESET_REQUESTED,
                mailConfig.isEnabled() ? SecurityEventStatus.SUCCESS : SecurityEventStatus.FAILURE,
                request,
                mailConfig.isEnabled()
                        ? "Password reset OTP email queued"
                        : "Password reset OTP generated; SMTP disabled (MAIL_ENABLED=false)"
        );
    }

    @Transactional(noRollbackFor = InvalidTokenException.class)
    public String verifyResetOtp(String rawEmail, String rawOtp, HttpServletRequest request) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        String clientIp = ClientRequestUtils.extractClientIp(request);
        rateLimitService.recordAttemptAndCheckLimit(
                "VERIFY_RESET_OTP_IP:" + TokenHashUtils.sha256Hex(clientIp),
                20,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );
        rateLimitService.recordAttemptAndCheckLimit(
                "VERIFY_RESET_OTP_USER:" + TokenHashUtils.sha256Hex(email),
                10,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new InvalidTokenException("Invalid or expired password reset OTP"));

        PasswordResetToken challenge = resetTokenRepository
                .findLatestActiveWithLockByUserIdAndPurpose(user.getId(), PURPOSE_PASSWORD_RESET)
                .orElseThrow(() -> new InvalidTokenException("No active password reset OTP found. Please request a new code."));

        Instant now = Instant.now();
        if (challenge.getExpiresAt().isBefore(now)) {
            challenge.setInvalidatedAt(now);
            resetTokenRepository.save(challenge);
            throw new InvalidTokenException("Password reset OTP has expired. Please request a new code.");
        }

        if (!StringUtils.hasText(challenge.getOtpDigest())) {
            throw new InvalidTokenException("This OTP has already been verified. Please request a new code.");
        }

        int maxAttempts = Math.max(1, mailConfig.getOtpMaxAttempts());
        if (challenge.getAttemptCount() >= maxAttempts) {
            challenge.setInvalidatedAt(now);
            resetTokenRepository.save(challenge);
            throw new InvalidTokenException("Maximum OTP attempts exceeded. Please request a new code.");
        }

        if (!otpService.matchesOtp(OtpService.PURPOSE_PASSWORD_RESET, email, rawOtp.trim(), challenge.getOtpDigest())) {
            int nextAttempts = challenge.getAttemptCount() + 1;
            challenge.setAttemptCount(nextAttempts);
            if (nextAttempts >= maxAttempts) {
                challenge.setInvalidatedAt(now);
            }
            resetTokenRepository.save(challenge);
            throw new InvalidTokenException(nextAttempts >= maxAttempts
                    ? "Incorrect OTP. Maximum attempts reached; please request a new OTP."
                    : "Incorrect reset OTP. Remaining attempts: " + (maxAttempts - nextAttempts));
        }

        // Consume OTP and mint single-use reset authorization token
        String rawResetAuthorizationToken = TokenHashUtils.generateOpaqueToken(36);
        challenge.setOtpDigest(null);
        challenge.setResetTokenHash(TokenHashUtils.sha256Hex(rawResetAuthorizationToken));
        challenge.setExpiresAt(now.plus(RESET_AUTHORIZATION_TTL_MINUTES, ChronoUnit.MINUTES));
        resetTokenRepository.save(challenge);

        rateLimitService.clearLimit("VERIFY_RESET_OTP_USER:" + TokenHashUtils.sha256Hex(email));

        auditService.recordEvent(
                user,
                SecurityEventType.PASSWORD_RESET_OTP_VERIFIED,
                SecurityEventStatus.SUCCESS,
                request,
                "Password reset OTP verified; single-use reset authorization issued"
        );
        return rawResetAuthorizationToken;
    }

    @Transactional
    public boolean createAndSendAdminActivationToken(User adminUser) {
        Instant now = Instant.now();
        resetTokenRepository.invalidateAllActiveForUser(adminUser.getId(), now);

        String rawToken = TokenHashUtils.generateOpaqueToken(32);
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(adminUser);
        token.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
        token.setPurpose(PURPOSE_ADMIN_INVITATION);
        token.setExpiresAt(now.plus(ADMIN_ACTIVATION_TTL_HOURS, ChronoUnit.HOURS));
        resetTokenRepository.save(token);

        emailNotificationService.queueAdminInvitation(adminUser, rawToken);
        return mailConfig.isEnabled();
    }

    @Transactional(readOnly = true)
    public String validateInvitationToken(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            throw new InvalidTokenException("Invitation token is required");
        }
        String hash = TokenHashUtils.sha256Hex(rawToken.trim());
        PasswordResetToken token = resetTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new InvalidTokenException("Invalid administrator invitation token"));
        if (!PURPOSE_ADMIN_INVITATION.equals(token.getPurpose())) {
            throw new InvalidTokenException("Invalid administrator invitation token");
        }
        if (token.getUsedAt() != null || token.getInvalidatedAt() != null) {
            throw new InvalidTokenException("Administrator invitation has already been used or superseded");
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidTokenException("Administrator invitation has expired");
        }
        return EmailOutboxService.maskEmail(token.getUser().getEmail());
    }

    @Transactional
    public void acceptInvitation(AcceptInvitationRequest req, HttpServletRequest request) {
        ResetPasswordRequest proxy = new ResetPasswordRequest();
        proxy.setToken(req.getToken());
        proxy.setNewPassword(req.getNewPassword());
        proxy.setConfirmPassword(req.getConfirmPassword());
        resetPassword(proxy, request);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest requestDto, HttpServletRequest request) {
        if (!requestDto.getNewPassword().equals(requestDto.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match");
        }

        String rawToken = requestDto.getEffectiveToken();
        if (!StringUtils.hasText(rawToken)) {
            throw new InvalidTokenException("Password reset authorization token is required");
        }

        String hash = TokenHashUtils.sha256Hex(rawToken);
        PasswordResetToken token = resetTokenRepository.findWithLockByResetTokenHash(hash)
                .or(() -> resetTokenRepository.findWithLockByTokenHash(hash))
                .orElseThrow(() -> new InvalidTokenException("Invalid password reset token"));

        Instant now = Instant.now();
        if (token.getUsedAt() != null) {
            throw new InvalidTokenException("Password reset token has already been used");
        }
        if (token.getInvalidatedAt() != null) {
            throw new InvalidTokenException("Password reset token has been invalidated");
        }
        if (token.getExpiresAt().isBefore(now)) {
            throw new InvalidTokenException("Password reset token has expired");
        }

        User user = userRepository.findByIdWithRoles(token.getUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        user.setPasswordHash(passwordEncoder.encode(requestDto.getNewPassword()));
        user.setPasswordChangeRequired(false);

        List<RoleName> roles = DtoMapper.extractSortedRoles(user);
        boolean wasPendingAdminActivation = user.getAccountStatus() == AccountStatus.PENDING
                && roles.contains(RoleName.ADMIN);
        if (wasPendingAdminActivation) {
            user.setEmailVerified(true);
            if (user.getEmailVerifiedAt() == null) {
                user.setEmailVerifiedAt(now);
            }
            user.setAccountStatus(AccountStatus.ACTIVE);
        }

        userRepository.save(user);

        token.setUsedAt(now);
        token.setOtpDigest(null);
        resetTokenRepository.save(token);

        refreshTokenService.revokeAllForUser(user.getId());

        notificationService.notifyUser(
                user,
                wasPendingAdminActivation ? "Administrator Account Activated" : "Password Reset Completed",
                wasPendingAdminActivation
                        ? "Your FreshBulk Administrator account is now active."
                        : "Your FreshBulk password was reset and previous sessions were signed out.",
                NotificationType.ACCOUNT_UPDATE,
                "USER",
                user.getId()
        );

        emailNotificationService.queuePasswordChangedEmail(user);

        auditService.recordEvent(
                user,
                wasPendingAdminActivation ? SecurityEventType.ADMIN_ACTIVATED : SecurityEventType.PASSWORD_RESET_COMPLETED,
                SecurityEventStatus.SUCCESS,
                request,
                wasPendingAdminActivation ? "Invited admin set password and activated account"
                        : "Password reset completed and active sessions revoked"
        );
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest requestDto, HttpServletRequest request) {
        if (!requestDto.getNewPassword().equals(requestDto.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(requestDto.getCurrentPassword(), user.getPasswordHash())) {
            auditService.recordEventInNewTransaction(
                    user,
                    SecurityEventType.PASSWORD_CHANGE,
                    SecurityEventStatus.FAILURE,
                    request,
                    "Current password mismatch during password change"
            );
            throw new BadRequestException("Current password is incorrect");
        }

        if (passwordEncoder.matches(requestDto.getNewPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from your current password");
        }

        user.setPasswordHash(passwordEncoder.encode(requestDto.getNewPassword()));
        user.setPasswordChangeRequired(false);
        userRepository.save(user);

        refreshTokenService.revokeAllForUser(user.getId());

        notificationService.notifyUser(
                user,
                "Password Changed",
                "Your FreshBulk account password was updated and all sessions were signed out.",
                NotificationType.ACCOUNT_UPDATE,
                "USER",
                user.getId()
        );

        emailNotificationService.queuePasswordChangedEmail(user);

        auditService.recordEvent(
                user,
                SecurityEventType.PASSWORD_CHANGE,
                SecurityEventStatus.SUCCESS,
                request,
                "Password changed and active sessions revoked"
        );
    }
}
