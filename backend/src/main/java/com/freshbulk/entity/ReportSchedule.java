package com.freshbulk.entity;

import com.freshbulk.enums.ReportFormat;
import com.freshbulk.enums.ReportScheduleFrequency;
import com.freshbulk.enums.ReportType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "report_schedules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportSchedule extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "schedule_name", nullable = false, length = 150)
    private String scheduleName;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 60)
    private ReportType reportType;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_format", nullable = false, length = 20)
    private ReportFormat reportFormat;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency", nullable = false, length = 20)
    private ReportScheduleFrequency frequency;

    @Builder.Default
    @Column(name = "cron_or_time", nullable = false, length = 40)
    private String cronOrTime = "07:00";

    @Builder.Default
    @Column(name = "timezone", nullable = false, length = 50)
    private String timezone = "Asia/Kolkata";

    @Lob
    @Column(name = "recipient_emails", nullable = false, columnDefinition = "TEXT")
    private String recipientEmails;

    @Lob
    @Column(name = "filter_params_json", columnDefinition = "TEXT")
    private String filterParamsJson;

    @Builder.Default
    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "last_run_at")
    private Instant lastRunAt;

    @Column(name = "next_run_at")
    private Instant nextRunAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Version
    @Builder.Default
    private Long version = 0L;
}
