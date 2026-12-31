package com.freshbulk.dto.erp;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class BusinessReportDtos {

    private BusinessReportDtos() {}

    @Data
    @Builder
    public static class DailyTrendPointDto {
        private LocalDate date;
        private String label;
        private BigDecimal sales;
        private BigDecimal purchases;
        private BigDecimal cogs;
        private BigDecimal grossProfit;
        private BigDecimal collectedPayments;
        private BigDecimal expenses;
        private BigDecimal wastageLoss;
    }

    @Data
    @Builder
    public static class CategoryBreakdownDto {
        private String label;
        private BigDecimal amount;
        private long count;
    }

    @Data
    @Builder
    public static class ProductProfitabilityDto {
        private Long productId;
        private String productName;
        private String sku;
        private BigDecimal soldQuantity;
        private BigDecimal recognizedRevenue;
        private BigDecimal cogs;
        private BigDecimal grossProfit;
        private BigDecimal grossMarginPercent;
    }

    @Data
    @Builder
    public static class BusinessDashboardDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private String timezone;
        private long ordersCount;
        private BigDecimal placedOrderValue;
        private BigDecimal recognizedSales;
        private BigDecimal purchasesTotal;
        private BigDecimal collectedCustomerPayments;
        private BigDecimal operatingExpenses;
        private BigDecimal cogs;
        private BigDecimal grossProfit;
        private BigDecimal operatingProfit;
        private BigDecimal outstandingCustomerCredit;
        private BigDecimal outstandingSupplierPayables;
        private BigDecimal availableInventoryValue;
        private long pendingPurchaseOrders;
        private long pendingQuotations;
        private long pendingReturnRequests;
        private BigDecimal stockWastageValue;
        private BigDecimal overduePaymentsAmount;
        private List<DailyTrendPointDto> trends;
        private List<CategoryBreakdownDto> expenseDistribution;
        private List<ProductProfitabilityDto> topProfitableVegetables;
    }

    @Data
    @Builder
    public static class ProfitLossReportDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private String revenueRecognitionPolicy;
        private String inventoryCostingPolicy;
        private BigDecimal placedOrderValue;
        private BigDecimal recognizedGrossSales;
        private BigDecimal salesDiscounts;
        private BigDecimal customerReturnCredits;
        private BigDecimal netSales;
        private BigDecimal costOfGoodsSold;
        private BigDecimal grossProfit;
        private BigDecimal grossMarginPercent;
        private BigDecimal operatingExpenses;
        private BigDecimal recognizedWastageLoss;
        private BigDecimal operatingProfit;
        private BigDecimal collectedPayments;
        private BigDecimal outstandingReceivables;
        private BigDecimal outstandingSupplierPayables;
        private List<CategoryBreakdownDto> expenseCategories;
        private List<ProductProfitabilityDto> productProfitability;
    }

    @Data
    @Builder
    public static class AgingBucketRowDto {
        private String partyType;
        private Long partyId;
        private String partyName;
        private String referenceNumber;
        private LocalDate dueDate;
        private long overdueDays;
        private String agingBucket;
        private BigDecimal outstandingAmount;
    }

    @Data
    @Builder
    public static class PaymentAgingReportDto {
        private BigDecimal notYetDue;
        private BigDecimal days1To15;
        private BigDecimal days16To30;
        private BigDecimal days31To60;
        private BigDecimal over60Days;
        private BigDecimal totalOutstanding;
        private List<AgingBucketRowDto> rows;
    }

    @Data
    @Builder
    public static class StockValuationRowDto {
        private Long productId;
        private String productName;
        private String sku;
        private String categoryName;
        private BigDecimal availableQuantity;
        private BigDecimal reservedQuantity;
        private BigDecimal weightedLandedUnitCost;
        private BigDecimal totalValuation;
    }

    @Data
    @Builder
    public static class QuotationConversionSummaryDto {
        private long totalQuotations;
        private long quotedCount;
        private long acceptedCount;
        private long convertedCount;
        private long rejectedOrExpiredCount;
        private BigDecimal conversionRatePercent;
        private BigDecimal convertedOrderTotal;
    }

    @Data
    @Builder
    public static class ErpAuditLogDto {
        private Long id;
        private String actorName;
        private String actorRole;
        private String action;
        private String resourceType;
        private Long resourceId;
        private String previousValue;
        private String newValue;
        private String reason;
        private String ipAddress;
        private Instant createdAt;
    }
}
