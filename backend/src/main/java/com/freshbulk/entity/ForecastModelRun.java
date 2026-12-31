package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "forecast_model_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ForecastModelRun extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_code", nullable = false, unique = true, length = 64)
    private String runCode;

    @Column(name = "forecast_domain", nullable = false, length = 30)
    private String forecastDomain;

    @Column(name = "horizon_days", nullable = false)
    private int horizonDays;

    @Builder.Default
    @Column(name = "models_evaluated", nullable = false)
    private int modelsEvaluated = 0;

    @Builder.Default
    @Column(name = "products_processed", nullable = false)
    private int productsProcessed = 0;

    @Builder.Default
    @Column(name = "insufficient_data_count", nullable = false)
    private int insufficientDataCount = 0;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "triggered_by")
    private Long triggeredBy;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "notes", length = 500)
    private String notes;
}
