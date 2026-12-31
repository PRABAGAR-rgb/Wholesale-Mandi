package com.freshbulk.dto.delivery;

import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.enums.PaymentMethod;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DeliveryPartnerReportDtos {

    private DeliveryPartnerReportDtos() {}

    public enum DatePreset {
        TODAY,
        YESTERDAY,
        THIS_WEEK,
        THIS_MONTH,
        LAST_MONTH,
        CUSTOM,
        ALL_TIME
    }

    public enum CodSettlementFilter {
        ALL,
        SETTLED,
        PENDING_SETTLEMENT,
        PARTIALLY_SETTLED,
        UNCOLLECTED,
        REVERSED,
        NON_COD
    }

    @Data
    @Builder
    public static class ReportFilter {
        private DatePreset datePreset;
        private LocalDate fromDate;
        private LocalDate toDate;
        private DeliveryStatus deliveryStatus;
        private PaymentMethod paymentMethod;
        private CodSettlementFilter codSettlementStatus;
    }

    @Data
    @Builder
    public static class DeliveryPartnerReportSummaryDto {
        private long totalOrders;
        private long deliveredOrders;
        private long cancelledOrders;
        private long activeOrOtherOrders;
        private BigDecimal totalOrderValue;
        private long onlinePaidOrderCount;
        private BigDecimal onlinePaidOrderValue;
        private long creditOrderCount;
        private BigDecimal creditOrderValue;
        private long codOrderCount;
        private BigDecimal codOrderValue;
        private BigDecimal totalCodCollected;
        private BigDecimal totalSettledAmount;
        private BigDecimal pendingSettlementAmount;
    }

    @Data
    @Builder
    public static class DeliveryReportOrderItemDto {
        private Long deliveryId;
        private Long orderId;
        private String orderNumber;
        private String trackingNumber;
        private Instant orderDate;
        private String customerName;
        private String productNames;
        private String quantitiesSummary;
        private BigDecimal totalWeightKg;
        private BigDecimal orderAmount;
        private String paymentMethod;
        private boolean codOrder;
        private BigDecimal codExpectedAmount;
        private BigDecimal collectedCodAmount;
        private BigDecimal settledAmount;
        private BigDecimal pendingSettlementAmount;
        private String codSettlementStatus;
        private String settlementReference;
        private LocalDate settlementDate;
        private String deliveryStatus;
        private Instant deliveryCompletionDate;
        private Instant codCollectedAt;
    }

    @Data
    @Builder
    public static class DeliveryReportSettlementDto {
        private Long settlementId;
        private String settlementReference;
        private LocalDate settlementDate;
        private String settlementMethod;
        private String settlementReferenceExternal;
        private BigDecimal totalCollectedAmount;
        private BigDecimal settledAmount;
        private String status;
        private String verifiedByName;
        private Instant verifiedAt;
        private String reversalReason;
        private String notes;
        private List<String> orderNumbers;
    }

    @Data
    @Builder
    public static class DeliveryPartnerReportResponseDto {
        private String reportId;
        private String businessName;
        private String brandTagline;
        private Long deliveryPartnerId;
        private String deliveryPartnerCode;
        private String deliveryPartnerName;
        private String vehicleInfo;
        private String selectedDatePreset;
        private String selectedDateRangeLabel;
        private LocalDate fromDate;
        private LocalDate toDate;
        private String appliedFiltersSummary;
        private Instant generatedAt;
        private String timezone;
        private DeliveryPartnerReportSummaryDto summary;
        private List<DeliveryReportOrderItemDto> orders;
        private List<DeliveryReportSettlementDto> settlements;
    }

    @Data
    @Builder
    public static class DeliveryReportAuditLogDto {
        private Long id;
        private String actorName;
        private String actorRole;
        private String action;
        private Long deliveryPartnerId;
        private String detailsJson;
        private String reason;
        private String ipAddress;
        private Instant createdAt;
    }
}
