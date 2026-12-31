package com.freshbulk.reporting.dto;

import com.freshbulk.enums.ReportFormat;
import com.freshbulk.enums.ReportScheduleFrequency;
import com.freshbulk.enums.ReportType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;

public final class ReportDtos {

    private ReportDtos() {
    }

    @Data
    public static class ReportGenerateRequest {
        @NotNull
        private ReportType reportType;
        @NotNull
        private ReportFormat reportFormat = ReportFormat.PDF;
        private LocalDate fromDate;
        private LocalDate toDate;
    }

    @Data
    public static class ReportScheduleRequest {
        @NotBlank
        @Size(max = 150)
        private String scheduleName;
        @NotNull
        private ReportType reportType;
        @NotNull
        private ReportFormat reportFormat = ReportFormat.PDF;
        @NotNull
        private ReportScheduleFrequency frequency = ReportScheduleFrequency.DAILY;
        @Size(max = 40)
        private String cronOrTime = "07:00";
        @NotBlank
        private String recipientEmails;
        private boolean enabled = true;
    }

    @Data
    @Builder
    public static class ReportTemplateDto {
        private Long id;
        private String templateCode;
        private String reportType;
        private String displayName;
        private String description;
        private String defaultFormat;
        private String requiredPermission;
    }

    @Data
    @Builder
    public static class ReportJobDto {
        private Long id;
        private String jobCode;
        private String reportType;
        private String reportFormat;
        private LocalDate fromDate;
        private LocalDate toDate;
        private String jobStatus;
        private String fileName;
        private Long fileSizeBytes;
        private Integer rowCount;
        private Instant startedAt;
        private Instant completedAt;
        private String errorMessage;
    }

    @Data
    @Builder
    public static class ReportScheduleDto {
        private Long id;
        private String scheduleName;
        private String reportType;
        private String reportFormat;
        private String frequency;
        private String cronOrTime;
        private String timezone;
        private String recipientEmails;
        private boolean enabled;
        private Instant lastRunAt;
        private Instant nextRunAt;
    }

    @Data
    @Builder
    public static class ReportExecutionHistoryDto {
        private Long id;
        private String idempotencyKey;
        private String reportType;
        private String executionStatus;
        private int recipientCount;
        private int sentCount;
        private int skippedUnverifiedCount;
        private String errorSummary;
        private Instant executedAt;
    }
}
