package com.freshbulk.entity;

import com.freshbulk.enums.ReportType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "report_execution_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportExecutionHistory extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id")
    private ReportSchedule schedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private ReportGenerationJob job;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 120)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 60)
    private ReportType reportType;

    @Column(name = "execution_status", nullable = false, length = 30)
    private String executionStatus;

    @Builder.Default
    @Column(name = "recipient_count", nullable = false)
    private int recipientCount = 0;

    @Builder.Default
    @Column(name = "sent_count", nullable = false)
    private int sentCount = 0;

    @Builder.Default
    @Column(name = "skipped_unverified_count", nullable = false)
    private int skippedUnverifiedCount = 0;

    @Column(name = "error_summary", length = 500)
    private String errorSummary;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;
}
