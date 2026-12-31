package com.freshbulk.reporting.service;

import com.freshbulk.config.AnalyticsProperties;
import com.freshbulk.entity.ReportExecutionHistory;
import com.freshbulk.entity.ReportSchedule;
import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.ReportScheduleFrequency;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.reporting.dto.ReportDtos;
import com.freshbulk.repository.ReportExecutionHistoryRepository;
import com.freshbulk.repository.ReportScheduleRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.service.BusinessSettingsService;
import com.freshbulk.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Schedules and delivers automated BI reports via centralized Gmail SMTP ONLY to verified,
 * authorized Admin / Super Admin recipients, with idempotency tracking.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportScheduler {

    private final ReportScheduleRepository scheduleRepository;
    private final ReportExecutionHistoryRepository historyRepository;
    private final ReportGenerationService generationService;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final AnalyticsProperties analyticsProperties;
    private final BusinessSettingsService settingsService;

    @Scheduled(cron = "${app.analytics.scheduled-reports-cron:0 0 7 * * *}")
    public void runDueSchedules() {
        if (!analyticsProperties.isScheduledReportsEnabled()) {
            return;
        }
        Instant now = Instant.now();
        for (ReportSchedule s : scheduleRepository.findByEnabledTrueAndNextRunAtLessThanEqual(now)) {
            try {
                executeScheduleNow(s.getId());
            } catch (Exception ex) {
                log.error("Scheduled report {} failed: {}", s.getScheduleName(), ex.getMessage());
            }
        }
    }

    @Transactional
    public ReportDtos.ReportExecutionHistoryDto executeScheduleNow(Long scheduleId) {
        ReportSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Report schedule not found: " + scheduleId));

        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);
        String idempotencyKey = "SCH-" + schedule.getId() + "-" + today + "-" + UUID.randomUUID().toString().substring(0, 6);

        LocalDate fromDate = switch (schedule.getFrequency()) {
            case DAILY -> today.minusDays(1);
            case WEEKLY -> today.minusDays(7);
            case MONTHLY -> today.minusDays(30);
        };

        var file = generationService.generateReportFile(
                schedule.getReportType(), schedule.getReportFormat(), fromDate, today, schedule.getCreatedBy(), false);

        String[] rawEmails = schedule.getRecipientEmails().split("[,;\\s]+");
        int totalCount = 0;
        int sentCount = 0;
        int skippedCount = 0;
        StringBuilder errSummary = new StringBuilder();

        for (String candidate : rawEmails) {
            String trimmed = candidate != null ? candidate.trim().toLowerCase(Locale.ROOT) : "";
            if (trimmed.isEmpty()) continue;
            totalCount++;

            Optional<User> userOpt = userRepository.findByEmailWithRoles(trimmed);
            boolean authorized = userOpt.isPresent()
                    && userOpt.get().isEmailVerified()
                    && userOpt.get().getAccountStatus() == AccountStatus.ACTIVE
                    && userOpt.get().getUserRoles().stream().anyMatch(ur ->
                    ur.getRole() != null && (ur.getRole().getName() == RoleName.SUPER_ADMIN || ur.getRole().getName() == RoleName.ADMIN));

            if (!authorized) {
                skippedCount++;
                continue;
            }

            try {
                String subject = "[Arun Wholesale Mandi] " + schedule.getScheduleName() + " (" + today + ")";
                String html = "<p>Attached is your scheduled wholesale BI report: <strong>"
                        + schedule.getReportType().name() + "</strong> (" + fromDate + " to " + today + ").</p>"
                        + "<p>Generated automatically by FreshBulk Business Intelligence.</p>";
                emailService.sendEmailWithAttachment(
                        trimmed, subject, html, "Attached scheduled BI report.",
                        file.filename(), file.bytes(), file.contentType());
                sentCount++;
            } catch (Exception ex) {
                errSummary.append(trimmed).append(": ").append(ex.getMessage()).append("; ");
            }
        }

        Instant now = Instant.now();
        schedule.setLastRunAt(now);
        schedule.setNextRunAt(computeNextRun(now, schedule.getFrequency()));
        scheduleRepository.save(schedule);

        String status = errSummary.length() > 0 && sentCount == 0 ? "FAILED" : (sentCount > 0 ? "SENT" : "SKIPPED_NO_VERIFIED_RECIPIENTS");
        ReportExecutionHistory history = historyRepository.save(ReportExecutionHistory.builder()
                .schedule(schedule)
                .job(file.job())
                .idempotencyKey(idempotencyKey)
                .reportType(schedule.getReportType())
                .executionStatus(status)
                .recipientCount(totalCount)
                .sentCount(sentCount)
                .skippedUnverifiedCount(skippedCount)
                .errorSummary(errSummary.length() > 0 ? errSummary.substring(0, Math.min(480, errSummary.length())) : null)
                .executedAt(now)
                .build());

        return toHistoryDto(history);
    }

    @Transactional
    public ReportDtos.ReportScheduleDto createSchedule(ReportDtos.ReportScheduleRequest req, Long createdBy) {
        ReportSchedule s = scheduleRepository.save(ReportSchedule.builder()
                .scheduleName(req.getScheduleName().trim())
                .reportType(req.getReportType())
                .reportFormat(req.getReportFormat())
                .frequency(req.getFrequency())
                .cronOrTime(req.getCronOrTime() != null ? req.getCronOrTime() : "07:00")
                .recipientEmails(req.getRecipientEmails().trim())
                .enabled(req.isEnabled())
                .nextRunAt(computeNextRun(Instant.now(), req.getFrequency()))
                .createdBy(createdBy)
                .build());
        return toScheduleDto(s);
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.ReportScheduleDto> listSchedules() {
        return scheduleRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toScheduleDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.ReportExecutionHistoryDto> listExecutionHistory() {
        return historyRepository.findTop50ByOrderByExecutedAtDesc().stream()
                .map(this::toHistoryDto)
                .toList();
    }

    @Transactional
    public ReportDtos.ReportScheduleDto toggleSchedule(Long id, boolean enabled) {
        ReportSchedule s = scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report schedule not found: " + id));
        s.setEnabled(enabled);
        return toScheduleDto(scheduleRepository.save(s));
    }

    private Instant computeNextRun(Instant from, ReportScheduleFrequency freq) {
        return switch (freq) {
            case DAILY -> from.plus(1, ChronoUnit.DAYS);
            case WEEKLY -> from.plus(7, ChronoUnit.DAYS);
            case MONTHLY -> from.plus(30, ChronoUnit.DAYS);
        };
    }

    private ReportDtos.ReportScheduleDto toScheduleDto(ReportSchedule s) {
        return ReportDtos.ReportScheduleDto.builder()
                .id(s.getId())
                .scheduleName(s.getScheduleName())
                .reportType(s.getReportType().name())
                .reportFormat(s.getReportFormat().name())
                .frequency(s.getFrequency().name())
                .cronOrTime(s.getCronOrTime())
                .timezone(s.getTimezone())
                .recipientEmails(s.getRecipientEmails())
                .enabled(s.isEnabled())
                .lastRunAt(s.getLastRunAt())
                .nextRunAt(s.getNextRunAt())
                .build();
    }

    private ReportDtos.ReportExecutionHistoryDto toHistoryDto(ReportExecutionHistory h) {
        return ReportDtos.ReportExecutionHistoryDto.builder()
                .id(h.getId())
                .idempotencyKey(h.getIdempotencyKey())
                .reportType(h.getReportType().name())
                .executionStatus(h.getExecutionStatus())
                .recipientCount(h.getRecipientCount())
                .sentCount(h.getSentCount())
                .skippedUnverifiedCount(h.getSkippedUnverifiedCount())
                .errorSummary(h.getErrorSummary())
                .executedAt(h.getExecutedAt())
                .build();
    }
}
