package com.freshbulk.entity;

import com.freshbulk.enums.ForecastDataQuality;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "demand_forecasts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemandForecast extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "run_id")
    private ForecastModelRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "forecast_date", nullable = false)
    private LocalDate forecastDate;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(name = "horizon_days", nullable = false)
    private int horizonDays;

    @Column(name = "model_name", nullable = false, length = 60)
    private String modelName;

    @Builder.Default
    @Column(name = "predicted_quantity_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal predictedQuantityKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "lower_bound_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal lowerBoundQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "upper_bound_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal upperBoundQtyKg = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "historical_days_used", nullable = false)
    private int historicalDaysUsed = 0;

    @Builder.Default
    @Column(name = "stockout_days_adjusted", nullable = false)
    private int stockoutDaysAdjusted = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_quality", nullable = false, length = 30)
    private ForecastDataQuality dataQuality;

    @Builder.Default
    @Column(name = "confidence_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal confidenceScore = BigDecimal.ZERO;

    @Column(name = "actual_quantity_kg", precision = 15, scale = 3)
    private BigDecimal actualQuantityKg;

    @Column(name = "status_message", length = 500)
    private String statusMessage;
}
