package com.freshbulk.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "forecast_evaluations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ForecastEvaluation extends CreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "run_id")
    private ForecastModelRun run;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "evaluation_date", nullable = false)
    private LocalDate evaluationDate;

    @Column(name = "forecast_domain", nullable = false, length = 30)
    private String forecastDomain;

    @Column(name = "model_name", nullable = false, length = 60)
    private String modelName;

    @Builder.Default
    @Column(name = "sample_count", nullable = false)
    private int sampleCount = 0;

    @Builder.Default
    @Column(name = "mae_value", nullable = false, precision = 15, scale = 4)
    private BigDecimal maeValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "rmse_value", nullable = false, precision = 15, scale = 4)
    private BigDecimal rmseValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "wape_pct", nullable = false, precision = 8, scale = 2)
    private BigDecimal wapePct = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "bias_value", nullable = false, precision = 15, scale = 4)
    private BigDecimal biasValue = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "baseline_mae", nullable = false, precision = 15, scale = 4)
    private BigDecimal baselineMae = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "beats_baseline", nullable = false)
    private boolean beatsBaseline = false;

    @Builder.Default
    @Column(name = "is_best_model", nullable = false)
    private boolean bestModel = false;

    @Column(name = "notes", length = 500)
    private String notes;
}
