package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import com.freshbulk.entity.EmailLog;
import com.freshbulk.entity.EmailOutbox;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.EmailOutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Transactional email outbox queue ensuring emails are persisted inside the business transaction
 * and dispatched asynchronously only after the database commit succeeds.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailOutboxService {

    private final EmailOutboxRepository outboxRepository;
    private final EmailLogRepository logRepository;
    private final PayloadCryptoService cryptoService;
    private final EmailRetryService emailRetryService;
    private final MailConfig mailConfig;
    private final JsonMapper jsonMapper;

    @Transactional
    public Long enqueueEmail(
            String eventId,
            User user,
            String recipientEmail,
            EmailType emailType,
            String templateName,
            String subject,
            Map<String, Object> templateVariables,
            boolean containsSensitiveOtp,
            Instant expiresAt
    ) {
        String effectiveEventId = StringUtils.hasText(eventId)
                ? eventId.trim()
                : emailType.name() + ":" + UUID.randomUUID();

        if (outboxRepository.existsByEventId(effectiveEventId)) {
            return outboxRepository.findByEventId(effectiveEventId)
                    .map(EmailOutbox::getId)
                    .orElse(null);
        }

        String normalizedEmail = recipientEmail.trim().toLowerCase(Locale.ROOT);
        if (user != null && emailType != EmailType.TEST_EMAIL) {
            String accountEmail = user.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!accountEmail.equals(normalizedEmail)) {
                throw new IllegalArgumentException("Recipient email must match the target user's registered account email");
            }
        }
        String jsonPayload = jsonMapper.writeValueAsString(templateVariables != null ? templateVariables : Map.of());
        String encryptedPayload = cryptoService.encrypt(jsonPayload);

        EmailOutbox outbox = new EmailOutbox();
        outbox.setEventId(effectiveEventId);
        outbox.setUser(user);
        outbox.setRecipientEmail(normalizedEmail);
        outbox.setEmailType(emailType);
        outbox.setTemplateName(templateName);
        outbox.setSubject(subject);
        outbox.setProtectedTemplatePayload(encryptedPayload);
        outbox.setContainsSensitiveOtp(containsSensitiveOtp);
        outbox.setStatus(EmailStatus.PENDING);
        outbox.setAttemptCount(0);
        outbox.setMaxAttempts(Math.max(1, mailConfig.getMaxRetryAttempts()));
        outbox.setNextAttemptAt(Instant.now());
        outbox.setExpiresAt(expiresAt);
        outbox = outboxRepository.save(outbox);

        EmailLog emailLog = new EmailLog();
        emailLog.setOutbox(outbox);
        emailLog.setUser(user);
        emailLog.setRecipientReference(maskEmail(normalizedEmail));
        emailLog.setEmailType(emailType);
        emailLog.setTemplateName(templateName);
        emailLog.setSubject(subject);
        emailLog.setStatus(EmailStatus.PENDING);
        emailLog.setAttemptCount(0);
        logRepository.save(emailLog);

        Long outboxId = outbox.getId();
        log.info("Email queued: jobId={} type={} containsOtp={}", outboxId, emailType, containsSensitiveOtp);
        dispatchAfterCommit(outboxId);
        return outboxId;
    }

    @Transactional
    public boolean enqueueAndSendImmediately(
            String eventId,
            User user,
            String recipientEmail,
            EmailType emailType,
            String templateName,
            String subject,
            Map<String, Object> templateVariables,
            boolean containsSensitiveOtp,
            Instant expiresAt
    ) {
        String effectiveEventId = StringUtils.hasText(eventId)
                ? eventId.trim()
                : emailType.name() + ":" + UUID.randomUUID();
        String normalizedEmail = recipientEmail.trim().toLowerCase(Locale.ROOT);
        if (user != null && emailType != EmailType.TEST_EMAIL) {
            String accountEmail = user.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!accountEmail.equals(normalizedEmail)) {
                throw new IllegalArgumentException("Recipient email must match the target user's registered account email");
            }
        }
        String jsonPayload = jsonMapper.writeValueAsString(templateVariables != null ? templateVariables : Map.of());
        String encryptedPayload = cryptoService.encrypt(jsonPayload);

        EmailOutbox outbox = new EmailOutbox();
        outbox.setEventId(effectiveEventId);
        outbox.setUser(user);
        outbox.setRecipientEmail(normalizedEmail);
        outbox.setEmailType(emailType);
        outbox.setTemplateName(templateName);
        outbox.setSubject(subject);
        outbox.setProtectedTemplatePayload(encryptedPayload);
        outbox.setContainsSensitiveOtp(containsSensitiveOtp);
        outbox.setStatus(EmailStatus.PENDING);
        outbox.setAttemptCount(0);
        outbox.setMaxAttempts(Math.max(1, mailConfig.getMaxRetryAttempts()));
        outbox.setNextAttemptAt(Instant.now());
        outbox.setExpiresAt(expiresAt);
        outbox = outboxRepository.save(outbox);

        EmailLog emailLog = new EmailLog();
        emailLog.setOutbox(outbox);
        emailLog.setUser(user);
        emailLog.setRecipientReference(maskEmail(normalizedEmail));
        emailLog.setEmailType(emailType);
        emailLog.setTemplateName(templateName);
        emailLog.setSubject(subject);
        emailLog.setStatus(EmailStatus.PENDING);
        emailLog.setAttemptCount(0);
        logRepository.save(emailLog);

        Long outboxId = outbox.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emailRetryService.processOutboxJobAsync(outboxId);
                }
            });
            return mailConfig.isEnabled();
        }
        return emailRetryService.processOutboxJob(outboxId);
    }

    private void dispatchAfterCommit(Long outboxId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emailRetryService.processOutboxJobAsync(outboxId);
                }
            });
        } else {
            emailRetryService.processOutboxJobAsync(outboxId);
        }
    }

    public static String maskEmail(String email) {
        if (!StringUtils.hasText(email) || !email.contains("@")) {
            return "***";
        }
        String trimmed = email.trim().toLowerCase(Locale.ROOT);
        int atIdx = trimmed.indexOf('@');
        String local = trimmed.substring(0, atIdx);
        String domain = trimmed.substring(atIdx + 1);
        if (local.length() <= 2) {
            return local.charAt(0) + "***@" + domain;
        }
        return local.substring(0, 2) + "***@" + domain;
    }
}
