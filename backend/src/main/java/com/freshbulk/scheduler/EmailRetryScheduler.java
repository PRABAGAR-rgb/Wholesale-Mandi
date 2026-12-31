package com.freshbulk.scheduler;

import com.freshbulk.enums.EmailStatus;
import com.freshbulk.repository.EmailOutboxRepository;
import com.freshbulk.service.EmailRetryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Periodic worker sweeping pending/retryable outbox emails, expiring overdue OTP jobs,
 * and recovering abandoned processing locks.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailRetryScheduler {

    private final EmailOutboxRepository outboxRepository;
    private final EmailRetryService emailRetryService;

    @Scheduled(fixedDelayString = "${app.mail.scheduler-delay-ms:10000}")
    public void processOutboxQueue() {
        Instant now = Instant.now();
        log.debug("EmailRetryScheduler sweep started");

        for (Long staleId : outboxRepository.findStaleProcessingJobIds(now.minus(5, ChronoUnit.MINUTES))) {
            emailRetryService.recoverStaleProcessingJob(staleId);
        }

        for (Long expiredOtpId : outboxRepository.findExpiredPendingOtpJobIds(now)) {
            emailRetryService.expireOverdueOtpJob(expiredOtpId);
        }

        List<Long> dueJobIds = outboxRepository.findDueJobIds(
                List.of(EmailStatus.PENDING, EmailStatus.FAILED),
                now,
                PageRequest.of(0, 20)
        );
        for (Long jobId : dueJobIds) {
            emailRetryService.processOutboxJob(jobId);
        }
    }
}
