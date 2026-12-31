package com.freshbulk.service;

import com.freshbulk.config.MailConfig;
import com.freshbulk.entity.EmailLog;
import com.freshbulk.entity.EmailOutbox;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.EmailDeliveryException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.EmailOutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Executes outbox email jobs with pessimistic locking, exponential backoff, OTP expiry checks,
 * and automatic redaction of sensitive OTP payloads after delivery or expiration.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailRetryService {

    private static final String REDACTED_PAYLOAD = "[REDACTED]";

    private final EmailOutboxRepository outboxRepository;
    private final EmailLogRepository logRepository;
    private final PayloadCryptoService cryptoService;
    private final EmailService emailService;
    private final MailConfig mailConfig;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate transactionTemplate;

    @Async("emailTaskExecutor")
    public void processOutboxJobAsync(Long outboxId) {
        processOutboxJob(outboxId);
    }

    public boolean processOutboxJob(Long outboxId) {
        JobPayload job = claimJob(outboxId);
        if (job == null) {
            return false;
        }

        log.info("Processing email job: jobId={}", job.outboxId());
        try {
            emailService.sendTemplateEmail(
                    List.of(job.recipientEmail()),
                    job.templateName(),
                    job.subject(),
                    job.variables()
            );
            markJobSent(job.outboxId(), job.containsSensitiveOtp());
            return true;
        } catch (EmailDeliveryException ex) {
            markJobFailed(job.outboxId(), ex);
            return false;
        } catch (Exception ex) {
            markJobFailed(
                    job.outboxId(),
                    new EmailDeliveryException("UNEXPECTED_MAIL_ERROR", ex.getMessage(), false, ex)
            );
            return false;
        }
    }

    public void manualRetryFromLog(Long logId) {
        transactionTemplate.executeWithoutResult(status -> {
            EmailLog emailLog = logRepository.findById(logId)
                    .orElseThrow(() -> new ResourceNotFoundException("Email log record not found"));

            EmailOutbox outbox = emailLog.getOutbox();
            if (outbox == null) {
                throw new BadRequestException("No queued outbox payload is associated with this email log");
            }
            if (outbox.getStatus() == EmailStatus.SENT) {
                throw new BadRequestException("Email has already been delivered to SMTP");
            }
            if (outbox.getStatus() == EmailStatus.EXPIRED
                    || (outbox.getExpiresAt() != null && outbox.getExpiresAt().isBefore(Instant.now()))) {
                outbox.setStatus(EmailStatus.EXPIRED);
                if (outbox.isContainsSensitiveOtp()) {
                    outbox.setProtectedTemplatePayload(REDACTED_PAYLOAD);
                }
                outboxRepository.save(outbox);
                syncLog(outbox, "OTP_EXPIRED", "Expired verification or reset OTP emails cannot be resent; issue a new challenge.");
                throw new BadRequestException("Expired verification or reset OTP emails cannot be resent. Ask the user to request a new OTP.");
            }
            if (REDACTED_PAYLOAD.equals(outbox.getProtectedTemplatePayload())) {
                throw new BadRequestException("Sensitive payload was already redacted and cannot be retried");
            }

            outbox.setStatus(EmailStatus.PENDING);
            outbox.setNextAttemptAt(Instant.now());
            outbox.setMaxAttempts(Math.max(outbox.getMaxAttempts(), outbox.getAttemptCount() + 1));
            outboxRepository.save(outbox);
            syncLog(outbox, null, null);
        });

        EmailLog refreshed = logRepository.findById(logId).orElse(null);
        if (refreshed != null && refreshed.getOutbox() != null) {
            processOutboxJob(refreshed.getOutbox().getId());
        }
    }

    public void expireOverdueOtpJob(Long outboxId) {
        transactionTemplate.executeWithoutResult(status -> outboxRepository.findWithLockById(outboxId).ifPresent(outbox -> {
            if (outbox.isContainsSensitiveOtp()
                    && outbox.getExpiresAt() != null
                    && !outbox.getExpiresAt().isAfter(Instant.now())
                    && (outbox.getStatus() == EmailStatus.PENDING || outbox.getStatus() == EmailStatus.FAILED)) {
                outbox.setStatus(EmailStatus.EXPIRED);
                outbox.setProcessedAt(Instant.now());
                outbox.setLockedAt(null);
                outbox.setProtectedTemplatePayload(REDACTED_PAYLOAD);
                outbox.setLastErrorCode("OTP_EXPIRED");
                outbox.setLastErrorMessage("OTP challenge expired before delivery");
                outboxRepository.save(outbox);
                syncLog(outbox, "OTP_EXPIRED", "OTP challenge expired before delivery");
            }
            log.info("Email job marked SENT: jobId={}", outboxId);
        }));
    }

    public void recoverStaleProcessingJob(Long outboxId) {
        transactionTemplate.executeWithoutResult(status -> outboxRepository.findWithLockById(outboxId).ifPresent(outbox -> {
            if (outbox.getStatus() == EmailStatus.PROCESSING) {
                Instant now = Instant.now();
                if (outbox.getExpiresAt() != null && !outbox.getExpiresAt().isAfter(now)) {
                    outbox.setStatus(EmailStatus.EXPIRED);
                    outbox.setProcessedAt(now);
                    if (outbox.isContainsSensitiveOtp()) {
                        outbox.setProtectedTemplatePayload(REDACTED_PAYLOAD);
                    }
                    syncLog(outbox, "OTP_EXPIRED", "Expired while worker stalled");
                } else {
                    outbox.setStatus(EmailStatus.FAILED);
                    outbox.setNextAttemptAt(now);
                    outbox.setLastErrorCode("STALE_PROCESSING_RECOVERED");
                    syncLog(outbox, "STALE_PROCESSING_RECOVERED", "Recovered abandoned email job");
                }
                outbox.setLockedAt(null);
                outboxRepository.save(outbox);
            }
            log.info("Email job marked SENT: jobId={}", outboxId);
        }));
    }

    @SuppressWarnings("unchecked")
    private JobPayload claimJob(Long outboxId) {
        return transactionTemplate.execute(status -> {
            EmailOutbox outbox = outboxRepository.findWithLockById(outboxId).orElse(null);
            if (outbox == null) {
                return null;
            }
            Instant now = Instant.now();
            if (outbox.getStatus() != EmailStatus.PENDING && outbox.getStatus() != EmailStatus.FAILED) {
                return null;
            }
            if (outbox.getNextAttemptAt() != null && outbox.getNextAttemptAt().isAfter(now)) {
                return null;
            }
            if (outbox.getAttemptCount() >= outbox.getMaxAttempts()) {
                return null;
            }
            if (outbox.getExpiresAt() != null && !outbox.getExpiresAt().isAfter(now)) {
                outbox.setStatus(EmailStatus.EXPIRED);
                outbox.setProcessedAt(now);
                outbox.setLockedAt(null);
                outbox.setLastErrorCode("OTP_EXPIRED");
                outbox.setLastErrorMessage("Email challenge expired before delivery");
                if (outbox.isContainsSensitiveOtp()) {
                    outbox.setProtectedTemplatePayload(REDACTED_PAYLOAD);
                }
                outboxRepository.save(outbox);
                syncLog(outbox, "OTP_EXPIRED", "Email challenge expired before delivery");
                return null;
            }
            if (REDACTED_PAYLOAD.equals(outbox.getProtectedTemplatePayload())) {
                outbox.setStatus(EmailStatus.EXPIRED);
                outbox.setProcessedAt(now);
                outboxRepository.save(outbox);
                syncLog(outbox, "PAYLOAD_REDACTED", "Payload already redacted");
                return null;
            }

            String decryptedJson = cryptoService.decrypt(outbox.getProtectedTemplatePayload());
            Map<String, Object> variables = jsonMapper.readValue(decryptedJson, Map.class);

            outbox.setStatus(EmailStatus.PROCESSING);
            outbox.setLockedAt(now);
            outbox.setAttemptCount(outbox.getAttemptCount() + 1);
            outboxRepository.save(outbox);
            syncLog(outbox, null, null);

            return new JobPayload(
                    outbox.getId(),
                    outbox.getRecipientEmail(),
                    outbox.getTemplateName(),
                    outbox.getSubject(),
                    variables,
                    outbox.isContainsSensitiveOtp()
            );
        });
    }

    private void markJobSent(Long outboxId, boolean scrubSensitivePayload) {
        transactionTemplate.executeWithoutResult(status -> outboxRepository.findWithLockById(outboxId).ifPresent(outbox -> {
            Instant now = Instant.now();
            outbox.setStatus(EmailStatus.SENT);
            outbox.setProcessedAt(now);
            outbox.setLockedAt(null);
            outbox.setLastErrorCode(null);
            outbox.setLastErrorMessage(null);
            if (scrubSensitivePayload) {
                outbox.setProtectedTemplatePayload(REDACTED_PAYLOAD);
            }
            outboxRepository.save(outbox);

            logRepository.findByOutboxId(outboxId).ifPresent(emailLog -> {
                emailLog.setStatus(EmailStatus.SENT);
                emailLog.setAttemptCount(outbox.getAttemptCount());
                emailLog.setErrorCode(null);
                emailLog.setErrorSummary(null);
                emailLog.setSentAt(now);
                logRepository.save(emailLog);
            });
            log.info("Email job marked SENT: jobId={}", outboxId);
        }));
    }

    private void markJobFailed(Long outboxId, EmailDeliveryException ex) {
        transactionTemplate.executeWithoutResult(status -> outboxRepository.findWithLockById(outboxId).ifPresent(outbox -> {
            Instant now = Instant.now();
            String errorCode = ex.getErrorCode() != null ? ex.getErrorCode() : "SMTP_FAILURE";
            String summary = sanitizeSummary(ex.getMessage());

            outbox.setStatus(EmailStatus.FAILED);
            outbox.setLockedAt(null);
            outbox.setProcessedAt(now);
            outbox.setLastErrorCode(errorCode);
            outbox.setLastErrorMessage(summary);

            if (ex.isPermanentFailure()) {
                outbox.setAttemptCount(outbox.getMaxAttempts());
            } else {
                long baseDelay = Math.max(5L, mailConfig.getRetryDelaySeconds());
                long multiplier = 1L << Math.min(4, Math.max(0, outbox.getAttemptCount() - 1));
                outbox.setNextAttemptAt(now.plus(baseDelay * multiplier, ChronoUnit.SECONDS));
            }
            outboxRepository.save(outbox);
            syncLog(outbox, errorCode, summary);
            log.warn("Email job marked FAILED: jobId={} type={} attempt={}/{} code={}",
                    outboxId, outbox.getEmailType(), outbox.getAttemptCount(), outbox.getMaxAttempts(), errorCode);
            log.info("Email job marked SENT: jobId={}", outboxId);
        }));
    }

    private void syncLog(EmailOutbox outbox, String errorCode, String errorSummary) {
        logRepository.findByOutboxId(outbox.getId()).ifPresent(emailLog -> {
            emailLog.setStatus(outbox.getStatus());
            emailLog.setAttemptCount(outbox.getAttemptCount());
            emailLog.setErrorCode(errorCode);
            emailLog.setErrorSummary(errorSummary);
            logRepository.save(emailLog);
        });
    }

    private String sanitizeSummary(String message) {
        if (message == null || message.isBlank()) {
            return "Email delivery failed";
        }
        String singleLine = message.replaceAll("[\\r\\n]+", " ").trim();
        return singleLine.length() > 450 ? singleLine.substring(0, 450) : singleLine;
    }

    private record JobPayload(
            Long outboxId,
            String recipientEmail,
            String templateName,
            String subject,
            Map<String, Object> variables,
            boolean containsSensitiveOtp
    ) {
    }
}
