package com.freshbulk.entity;

import com.freshbulk.enums.ForecastDataQuality;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "price_forecasts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PriceForecast extends BaseEntity {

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
    @Column(name = "current_selling_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentSellingPrice = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "predicted_selling_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal predictedSellingPrice = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "current_purchase_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentPurchaseCost = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "predicted_purchase_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal predictedPurchaseCost = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "volatility_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal volatilityPct = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "expected_margin_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal expectedMarginPct = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "trend_direction", nullable = false, length = 20)
    private String trendDirection = "STABLE";

    @Enumerated(EnumType.STRING)
    @Column(name = "data_quality", nullable = false, length = 30)
    private ForecastDataQuality dataQuality;

    @Column(name = "status_message", length = 500)
    private String statusMessage;
}
