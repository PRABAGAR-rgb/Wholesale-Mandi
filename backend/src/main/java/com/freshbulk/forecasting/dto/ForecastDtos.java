package com.freshbulk.forecasting.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ForecastDtos {

    private ForecastDtos() {
    }

    @Data
    @Builder
    public static class DemandForecastItemDto {
        private Long productId;
        private String productName;
        private String sku;
        private LocalDate forecastDate;
        private LocalDate targetDate;
        private int horizonDays;
        private String modelName;
        private BigDecimal predictedQuantityKg;
        private BigDecimal lowerBoundQtyKg;
        private BigDecimal upperBoundQtyKg;
        private int historicalDaysUsed;
        private int stockoutDaysAdjusted;
        private String dataQuality;
        private BigDecimal confidenceScore;
        private BigDecimal actualQuantityKg;
        private String statusMessage;
    }

    @Data
    @Builder
    public static class PriceForecastItemDto {
        private Long productId;
        private String productName;
        private String sku;
        private LocalDate forecastDate;
        private LocalDate targetDate;
        private int horizonDays;
        private String modelName;
        private BigDecimal currentSellingPrice;
        private BigDecimal predictedSellingPrice;
        private BigDecimal currentPurchaseCost;
        private BigDecimal predictedPurchaseCost;
        private BigDecimal volatilityPct;
        private BigDecimal expectedMarginPct;
        private String trendDirection;
        private String dataQuality;
        private String statusMessage;
    }

    @Data
    @Builder
    public static class ForecastAccuracyItemDto {
        private Long productId;
        private String productName;
        private LocalDate evaluationDate;
        private String forecastDomain;
        private String modelName;
        private int sampleCount;
        private BigDecimal maeValue;
        private BigDecimal rmseValue;
        private BigDecimal wapePct;
        private BigDecimal biasValue;
        private BigDecimal baselineMae;
        private boolean beatsBaseline;
        private boolean bestModel;
        private String notes;
    }

    @Data
    @Builder
    public static class ForecastRunSummaryDto {
        private String runCode;
        private String forecastDomain;
        private int horizonDays;
        private int productsProcessed;
        private int insufficientDataCount;
        private String status;
        private Instant startedAt;
        private Instant completedAt;
        private String notes;
    }

    @Data
    @Builder
    public static class DemandForecastBoardDto {
        private LocalDate forecastDate;
        private int horizonDays;
        private ForecastRunSummaryDto latestRun;
        private List<DemandForecastItemDto> forecasts;
    }

    @Data
    @Builder
    public static class PriceForecastBoardDto {
        private LocalDate forecastDate;
        private int horizonDays;
        private List<PriceForecastItemDto> forecasts;
    }
}
