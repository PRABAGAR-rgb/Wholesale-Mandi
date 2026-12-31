package com.freshbulk.intelligence.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class IntelligenceDtos {

    private IntelligenceDtos() {
    }

    @Data
    @Builder
    public static class ReplenishmentItemDto {
        private Long id;
        private String recommendationCode;
        private Long productId;
        private String productName;
        private String sku;
        private Long preferredSupplierId;
        private String supplierName;
        private LocalDate recommendationDate;
        private BigDecimal currentAvailableQtyKg;
        private BigDecimal reservedQtyKg;
        private BigDecimal incomingPoQtyKg;
        private BigDecimal expiringSoonQtyKg;
        private BigDecimal forecastDailyDemandKg;
        private int leadTimeDays;
        private BigDecimal safetyStockKg;
        private BigDecimal reorderPointKg;
        private BigDecimal suggestedOrderQtyKg;
        private BigDecimal approvedOrderQtyKg;
        private BigDecimal estimatedUnitCost;
        private BigDecimal estimatedTotalCost;
        private String urgencyLevel;
        private String status;
        private String rationale;
        private Long draftPurchaseOrderId;
        private String reviewNotes;
    }

    @Data
    public static class ApproveReplenishmentRequest {
        @DecimalMin("0.001")
        private BigDecimal overrideQuantityKg;
        private Long supplierId;
        private boolean createDraftPurchaseOrder = true;
        @Size(max = 500)
        private String reviewNotes;
    }

    @Data
    public static class RejectReplenishmentRequest {
        @Size(max = 500)
        private String reason;
    }

    @Data
    @Builder
    public static class InventoryRiskItemDto {
        private Long id;
        private Long batchId;
        private String batchNumber;
        private Long productId;
        private String productName;
        private LocalDate assessmentDate;
        private BigDecimal availableQtyKg;
        private int daysRemainingToExpiry;
        private BigDecimal forecastDailySalesKg;
        private BigDecimal expectedSellableQtyKg;
        private BigDecimal atRiskQtyKg;
        private BigDecimal atRiskValue;
        private String riskLevel;
        private String recommendedAction;
    }

    @Data
    @Builder
    public static class BusinessAnomalyDto {
        private String anomalyCode;
        private String anomalyType;
        private String severity;
        private String entityType;
        private Long entityId;
        private String metricName;
        private BigDecimal expectedValue;
        private BigDecimal observedValue;
        private BigDecimal deviationPct;
        private String summary;
        private Instant detectedAt;
    }

    @Data
    @Builder
    public static class SmartAlertDto {
        private Long id;
        private String alertCode;
        private String category;
        private String severity;
        private String title;
        private String description;
        private String recommendedAction;
        private String relatedEntityType;
        private Long relatedEntityId;
        private String status;
        private Instant createdAt;
        private Instant acknowledgedAt;
        private Instant resolvedAt;
        private String resolutionNotes;
    }

    @Data
    public static class AlertActionRequest {
        @Size(max = 500)
        private String notes;
    }
}
