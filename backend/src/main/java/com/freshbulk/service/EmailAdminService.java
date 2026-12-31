package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import com.freshbulk.dto.email.EmailLogDto;
import com.freshbulk.dto.email.EmailServiceStatusDto;
import com.freshbulk.dto.email.EmailStatisticsDto;
import com.freshbulk.dto.email.SendTestEmailRequest;
import com.freshbulk.entity.EmailLog;
import com.freshbulk.entity.EmailOutbox;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.SecurityEventStatus;
import com.freshbulk.enums.SecurityEventType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.util.TokenHashUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Super Admin email observability, sanitized status reporting, safe test-email dispatch, and manual retry service.
 */
@Service
@RequiredArgsConstructor
public class EmailAdminService {

    private final MailConfig mailConfig;
    private final Environment environment;
    private final EmailLogRepository emailLogRepository;
    private final EmailOutboxService outboxService;
    private final EmailRetryService emailRetryService;
    private final EmailService emailService;
    private final UserRepository userRepository;
    private final AuthRateLimitService rateLimitService;
    private final SecurityAuditService auditService;

    @Transactional(readOnly = true)
    public EmailServiceStatusDto getStatus() {
        return getStatus(false);
    }

    @Transactional(readOnly = true)
    public EmailServiceStatusDto getStatus(boolean runConnectionTest) {
        String host = environment.getProperty("spring.mail.host", "");
        String username = environment.getProperty("spring.mail.username", "");
        String password = environment.getProperty("spring.mail.password", "");
        int port = environment.getProperty("spring.mail.port", Integer.class, 587);
        boolean smtpAuth = environment.getProperty("spring.mail.properties.mail.smtp.auth", Boolean.class, true);
        boolean startTlsReq = environment.getProperty("spring.mail.properties.mail.smtp.starttls.required", Boolean.class, true);
        boolean devMode = environment.acceptsProfiles(Profiles.of("dev")) || !mailConfig.isEnabled();
        boolean credentialsConfigured = StringUtils.hasText(username) && StringUtils.hasText(password);

        EmailService.SmtpConnectionResult connResult = runConnectionTest
                ? emailService.testSmtpConnection()
                : new EmailService.SmtpConnectionResult(
                        mailConfig.isEnabled()
                                ? (credentialsConfigured && StringUtils.hasText(host) ? "CONFIGURED" : "MISSING_CREDENTIALS")
                                : "DISABLED",
                        mailConfig.isEnabled()
                                ? "Click Test SMTP Connection to verify live Gmail authentication."
                                : "Email delivery is disabled (MAIL_ENABLED=false)."
                );

        Instant lastSentAt = emailLogRepository.findTopByStatusOrderBySentAtDesc(EmailStatus.SENT)
                .map(EmailLog::getSentAt)
                .orElse(null);
        EmailLog lastFailure = emailLogRepository
                .findTopByStatusInOrderByCreatedAtDesc(List.of(EmailStatus.FAILED, EmailStatus.EXPIRED))
                .orElse(null);

        String statusMessage = mailConfig.isEnabled()
                ? (StringUtils.hasText(host) && credentialsConfigured
                        ? "SMTP transport enabled (" + host + ":" + port + ")"
                        : "MAIL_ENABLED=true but SMTP host or credentials are missing")
                : "Development safe mode (MAIL_ENABLED=false): outbox jobs are queued and logged without external SMTP delivery.";

        return EmailServiceStatusDto.builder()
                .mailEnabled(mailConfig.isEnabled())
                .developmentMode(devMode)
                .smtpHostConfigured(StringUtils.hasText(host))
                .smtpCredentialsConfigured(credentialsConfigured)
                .smtpHost(StringUtils.hasText(host) ? host : "not-configured")
                .smtpPort(port)
                .smtpAuthEnabled(smtpAuth)
                .startTlsRequired(startTlsReq)
                .senderName(mailConfig.getFromName())
                .senderAddressMasked(EmailOutboxService.maskEmail(mailConfig.getEffectiveFromAddress()))
                .replyToMasked(StringUtils.hasText(mailConfig.getReplyTo())
                        ? EmailOutboxService.maskEmail(mailConfig.getReplyTo()) : "not-set")
                .businessNotificationEmailMasked(StringUtils.hasText(mailConfig.getEffectiveBusinessNotificationEmail())
                        ? EmailOutboxService.maskEmail(mailConfig.getEffectiveBusinessNotificationEmail()) : "not-set")
                .smtpConnectionStatus(connResult.status())
                .smtpConnectionMessage(connResult.message())
                .schedulerEnabled(true)
                .schedulerIntervalSeconds(Math.max(1L, mailConfig.getSchedulerDelayMs() / 1000L))
                .lastSuccessfulSentAt(lastSentAt)
                .lastFailureErrorCode(lastFailure != null ? lastFailure.getErrorCode() : null)
                .lastFailureSummary(lastFailure != null ? lastFailure.getErrorSummary() : null)
                .maxRetryAttempts(mailConfig.getMaxRetryAttempts())
                .retryDelaySeconds(mailConfig.getRetryDelaySeconds())
                .otpExpiryMinutes(mailConfig.getVerificationOtpExpiryMinutes())
                .resendCooldownSeconds(mailConfig.getOtpResendCooldownSeconds())
                .allowedTestRecipients(mailConfig.getAllowedTestRecipientList())
                .statusMessage(statusMessage)
                .build();
    }

    @Transactional(readOnly = true)
    public EmailStatisticsDto getStatistics() {
        long sent = emailLogRepository.countByStatus(EmailStatus.SENT);
        long pending = emailLogRepository.countByStatus(EmailStatus.PENDING);
        long processing = emailLogRepository.countByStatus(EmailStatus.PROCESSING);
        long failed = emailLogRepository.countByStatus(EmailStatus.FAILED);
        long expired = emailLogRepository.countByStatus(EmailStatus.EXPIRED);
        long total = sent + pending + processing + failed + expired;

        long completedDenominator = sent + failed + expired;
        double rate = completedDenominator > 0
                ? Math.round(((double) sent / completedDenominator) * 1000.0) / 10.0
                : 0.0;

        Map<EmailType, Long> byType = new LinkedHashMap<>();
        for (Object[] row : emailLogRepository.countGroupedByType()) {
            byType.put((EmailType) row[0], (Long) row[1]);
        }

        List<EmailLogDto> recent = emailLogRepository
                .searchLogs(null, null, null, null, null, PageRequest.of(0, 8))
                .map(this::toLogDto)
                .getContent();

        return EmailStatisticsDto.builder()
                .totalEmails(total)
                .sentCount(sent)
                .pendingCount(pending)
                .processingCount(processing)
                .failedCount(failed)
                .expiredCount(expired)
                .smtpAcceptanceRatePercent(rate)
                .byType(byType)
                .recentActivity(recent)
                .note("Metrics reflect server outbox states and SMTP acceptance, not external inbox read receipts.")
                .build();
    }

    @Transactional(readOnly = true)
    public Page<EmailLogDto> searchLogs(
            EmailStatus status,
            EmailType emailType,
            Instant fromDate,
            Instant toDate,
            String search,
            Pageable pageable
    ) {
        String normalizedSearch = StringUtils.hasText(search) ? search.trim() : null;
        return emailLogRepository.searchLogs(status, emailType, fromDate, toDate, normalizedSearch, pageable)
                .map(this::toLogDto);
    }

    public Map<String, Object> sendTestEmail(
            SendTestEmailRequest req,
            Long actorUserId,
            String actorEmail,
            HttpServletRequest httpRequest
    ) {
        if (!req.isConfirmed()) {
            throw new BadRequestException("Please confirm before sending a test email.");
        }

        rateLimitService.recordAttemptAndCheckLimit(
                "TEST_EMAIL_ADMIN:" + actorUserId,
                5,
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)
        );

        String targetEmail = req.getRecipientEmail().trim().toLowerCase(Locale.ROOT);
        List<String> allowed = mailConfig.getAllowedTestRecipientList();
        if (allowed.isEmpty()) {
            if (!targetEmail.equalsIgnoreCase(actorEmail)) {
                throw new ForbiddenActionException(
                        "MAIL_ALLOWED_TEST_RECIPIENTS is not configured; test emails are restricted to your own Super Admin email ("
                                + EmailOutboxService.maskEmail(actorEmail) + ")."
                );
            }
        } else if (!allowed.contains(targetEmail)) {
            throw new ForbiddenActionException("Recipient is not in the configured MAIL_ALLOWED_TEST_RECIPIENTS allowlist.");
        }

        TemplateSpec spec = resolveSafeTestTemplate(req.getTemplateType());
        User actor = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Super Admin user not found"));

        boolean dispatched = outboxService.enqueueAndSendImmediately(
                null,
                actor,
                targetEmail,
                EmailType.TEST_EMAIL,
                spec.templateName(),
                "Arun Wholesale Mandi \u2013 Email Service Test",
                spec.variables(),
                false,
                null
        );

        auditService.recordEvent(
                actor,
                SecurityEventType.EMAIL_TEST_SENT,
                dispatched ? SecurityEventStatus.SUCCESS : SecurityEventStatus.FAILURE,
                httpRequest,
                "Super Admin triggered test email template=" + req.getTemplateType()
                        + " to=" + EmailOutboxService.maskEmail(targetEmail) + " dispatched=" + dispatched
        );

        return Map.of(
                "dispatched", dispatched,
                "mailEnabled", mailConfig.isEnabled(),
                "recipientMasked", EmailOutboxService.maskEmail(targetEmail),
                "message", dispatched
                        ? "Test email accepted by configured SMTP server."
                        : (mailConfig.isEnabled()
                        ? "SMTP server rejected or failed to accept the test email. Inspect Email Logs for sanitized error code."
                        : "MAIL_ENABLED=false: test email job was recorded in outbox/logs without sending over external SMTP.")
        );
    }

    public EmailLogDto retryLog(Long logId, Long actorUserId, HttpServletRequest httpRequest) {
        emailRetryService.manualRetryFromLog(logId);
        User actor = userRepository.findById(actorUserId).orElse(null);
        auditService.recordEvent(
                actor,
                SecurityEventType.EMAIL_RETRY_TRIGGERED,
                SecurityEventStatus.SUCCESS,
                httpRequest,
                "Super Admin triggered manual retry for emailLogId=" + logId
        );
        EmailLog updated = emailLogRepository.findById(logId)
                .orElseThrow(() -> new ResourceNotFoundException("Email log record not found"));
        return toLogDto(updated);
    }

    private TemplateSpec resolveSafeTestTemplate(EmailType type) {
        String baseUrl = mailConfig.getFrontendUrl();
        return switch (type) {
            case WELCOME, TEST_EMAIL -> new TemplateSpec(
                    "welcome",
                    "Welcome to Arun Wholesale Mandi (FreshBulk)",
                    Map.of("recipientName", "Super Admin Tester", "pendingApproval", false, "actionUrl", baseUrl)
            );
            case LOGIN_ALERT -> new TemplateSpec(
                    "login-alert",
                    "Arun Wholesale Mandi - New Sign-In Alert",
                    Map.of(
                            "recipientName", "Super Admin Tester",
                            "loginTime", Instant.now().toString(),
                            "browserLabel", "Admin Diagnostics",
                            "deviceSummary", "Super Admin Console",
                            "actionUrl", baseUrl + "/profile/security"
                    )
            );
            case PASSWORD_CHANGED -> new TemplateSpec(
                    "password-changed",
                    "Arun Wholesale Mandi - Password Updated",
                    Map.of("recipientName", "Super Admin Tester", "actionUrl", baseUrl + "/login")
            );
            case SUPPLIER_APPROVED -> new TemplateSpec(
                    "supplier-approved",
                    "Arun Wholesale Mandi - Supplier Application Approved",
                    Map.of("recipientName", "Supplier Tester", "businessName", "Test Mandi Farm", "actionUrl", baseUrl + "/login")
            );
            case DELIVERY_PARTNER_APPROVED -> new TemplateSpec(
                    "delivery-partner-approved",
                    "Arun Wholesale Mandi - Delivery Partner Approved",
                    Map.of("recipientName", "Delivery Tester", "actionUrl", baseUrl + "/login")
            );
            default -> throw new BadRequestException(
                    "Only non-sensitive operational templates (WELCOME, LOGIN_ALERT, PASSWORD_CHANGED, SUPPLIER_APPROVED, DELIVERY_PARTNER_APPROVED, TEST_EMAIL) can be sent via test email."
            );
        };
    }

    private EmailLogDto toLogDto(EmailLog l) {
        EmailOutbox outbox = l.getOutbox();
        boolean retryable = outbox != null
                && l.getStatus() == EmailStatus.FAILED
                && !outbox.isContainsSensitiveOtp()
                && (outbox.getExpiresAt() == null || outbox.getExpiresAt().isAfter(Instant.now()));

        return EmailLogDto.builder()
                .id(l.getId())
                .outboxId(outbox != null ? outbox.getId() : null)
                .recipientReference(l.getRecipientReference())
                .emailType(l.getEmailType())
                .templateName(l.getTemplateName())
                .subject(l.getSubject())
                .status(l.getStatus())
                .attemptCount(l.getAttemptCount())
                .errorCode(l.getErrorCode())
                .errorSummary(l.getErrorSummary())
                .createdAt(l.getCreatedAt())
                .sentAt(l.getSentAt())
                .retryable(retryable)
                .build();
    }

    private record TemplateSpec(String templateName, String subject, Map<String, Object> variables) {
    }
}
