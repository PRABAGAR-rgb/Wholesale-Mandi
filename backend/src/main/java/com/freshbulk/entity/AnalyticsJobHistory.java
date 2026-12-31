package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "analytics_job_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsJobHistory extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_name", nullable = false, length = 80)
    private String jobName;

    @Column(name = "run_key", nullable = false, unique = true, length = 100)
    private String runKey;

    @Column(name = "job_status", nullable = false, length = 30)
    private String jobStatus;

    @Builder.Default
    @Column(name = "records_processed", nullable = false)
    private int recordsProcessed = 0;

    @Column(name = "triggered_by")
    private Long triggeredBy;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "summary_message", length = 500)
    private String summaryMessage;

    @Column(name = "error_message", length = 500)
    private String errorMessage;
}
