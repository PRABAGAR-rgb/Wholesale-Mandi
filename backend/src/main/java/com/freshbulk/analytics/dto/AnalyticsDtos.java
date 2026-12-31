package com.freshbulk.analytics.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    @Data
    @Builder
    public static class GrowthMetric {
        private BigDecimal currentValue;
        private BigDecimal previousValue;
        private BigDecimal absoluteChange;
        private BigDecimal percentageChange;
        private String comparisonBasis;
        private boolean noPriorBaseline;
    }

    @Data
    @Builder
    public static class DailyTrendPoint {
        private LocalDate date;
        private BigDecimal grossSales;
        private BigDecimal netSales;
        private BigDecimal netProfit;
        private int orderCount;
        private BigDecimal volumeKg;
    }

    @Data
    @Builder
    public static class CategoryBreakdownPoint {
        private Long categoryId;
        private String categoryName;
        private BigDecimal revenue;
        private BigDecimal volumeKg;
        private int orderCount;
        private BigDecimal sharePct;
    }

    @Data
    @Builder
    public static class ExecutiveDashboardDto {
        private String periodPreset;
        private LocalDate fromDate;
        private LocalDate toDate;
        private LocalDate previousFromDate;
        private LocalDate previousToDate;
        private String currency;
        private String timezone;

        private BigDecimal todayRevenue;
        private BigDecimal monthRevenue;
        private BigDecimal yearRevenue;
        private BigDecimal grossSales;
        private BigDecimal netSales;
        private BigDecimal grossProfit;
        private BigDecimal netProfit;
        private BigDecimal totalExpenses;
        private BigDecimal totalWastageLoss;
        private BigDecimal gstCollected;
        private BigDecimal paymentCollected;
        private BigDecimal refundsIssued;

        private GrowthMetric revenueGrowth;
        private GrowthMetric orderGrowth;
        private GrowthMetric profitGrowth;
        private GrowthMetric aovGrowth;

        private int totalOrders;
        private int completedOrders;
        private int cancelledOrders;
        private int pendingOrders;
        private BigDecimal averageOrderValue;
        private int activeBuyingCustomers;

        private int lowStockSkus;
        private int outOfStockSkus;
        private int expiringSoonBatches;
        private BigDecimal totalInventoryValuation;
        private int pendingSupplierApprovals;
        private int openSmartAlerts;
        private BigDecimal deliveryOnTimePct;
        private BigDecimal pendingCodSettlementAmount;

        private List<DailyTrendPoint> salesAndProfitTrend;
        private List<CategoryBreakdownPoint> topCategories;
        private List<SmartAlertSummaryDto> urgentAlerts;
        private Instant generatedAt;
    }

    @Data
    @Builder
    public static class SmartAlertSummaryDto {
        private String alertCode;
        private String category;
        private String severity;
        private String title;
        private String description;
        private String status;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class SalesAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private BigDecimal grossSales;
        private BigDecimal discountTotal;
        private BigDecimal refundTotal;
        private BigDecimal netSales;
        private BigDecimal taxTotal;
        private int totalOrders;
        private int completedOrders;
        private int cancelledOrders;
        private BigDecimal averageOrderValue;
        private BigDecimal totalQuantityKg;
        private BigDecimal repeatCustomerOrderPct;
        private Map<String, Integer> orderStatusDistribution;
        private Map<String, BigDecimal> paymentMethodRevenue;
        private Map<Integer, Integer> hourlyOrderDistribution;
        private List<DailyTrendPoint> dailyTrend;
        private List<CategoryBreakdownPoint> categorySales;
    }

    @Data
    @Builder
    public static class ProductPerformanceItemDto {
        private Long productId;
        private String sku;
        private String productName;
        private String categoryName;
        private String supplierName;
        private BigDecimal soldQuantityKg;
        private BigDecimal grossRevenue;
        private BigDecimal netRevenue;
        private BigDecimal estimatedCost;
        private BigDecimal grossProfit;
        private BigDecimal grossMarginPct;
        private BigDecimal wastageQtyKg;
        private BigDecimal wastageRatePct;
        private BigDecimal availableStockKg;
        private BigDecimal stockTurnoverRatio;
        private String velocityClass;
    }

    @Data
    @Builder
    public static class ProductAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private int totalActiveProducts;
        private int fastMovingCount;
        private int slowMovingCount;
        private int deadStockCount;
        private List<ProductPerformanceItemDto> topRevenueProducts;
        private List<ProductPerformanceItemDto> topMarginProducts;
        private List<ProductPerformanceItemDto> highWastageProducts;
        private List<ProductPerformanceItemDto> allProducts;
    }

    @Data
    @Builder
    public static class InventoryBatchRiskSummaryDto {
        private Long batchId;
        private String batchNumber;
        private Long productId;
        private String productName;
        private String supplierName;
        private BigDecimal availableQtyKg;
        private BigDecimal reservedQtyKg;
        private LocalDate expiryDate;
        private int daysToExpiry;
        private BigDecimal estimatedValue;
        private String riskLevel;
    }

    @Data
    @Builder
    public static class InventoryAnalyticsDto {
        private LocalDate asOfDate;
        private int totalSkus;
        private int inStockSkus;
        private int lowStockSkus;
        private int outOfStockSkus;
        private int expiringWithin3DaysCount;
        private int expiringWithin7DaysCount;
        private int expiredBatchesCount;
        private BigDecimal totalAvailableQtyKg;
        private BigDecimal totalReservedQtyKg;
        private BigDecimal totalStockValuation;
        private BigDecimal weightedTurnoverRatio;
        private List<InventoryBatchRiskSummaryDto> expiringBatches;
        private List<DailyTrendPoint> stockTrend;
    }

    @Data
    @Builder
    public static class WastageBreakdownPoint {
        private String key;
        private BigDecimal qtyKg;
        private BigDecimal costImpact;
        private int incidentCount;
    }

    @Data
    @Builder
    public static class WastageAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private BigDecimal totalWastageQtyKg;
        private BigDecimal totalWastageCost;
        private BigDecimal wastagePctOfStockMoved;
        private int totalWastageRecords;
        private List<WastageBreakdownPoint> byReason;
        private List<WastageBreakdownPoint> byProduct;
        private List<WastageBreakdownPoint> bySupplier;
        private List<DailyTrendPoint> dailyWastageTrend;
    }

    @Data
    @Builder
    public static class CustomerSegmentSummaryDto {
        private Long customerId;
        private String businessName;
        private String businessType;
        private String rfmSegment;
        private int recencyDays;
        private int frequencyOrders;
        private BigDecimal monetarySpend;
        private BigDecimal averageOrderValue;
        private BigDecimal rfmCompositeScore;
        private BigDecimal creditLimit;
        private BigDecimal creditUsed;
        private BigDecimal creditUtilizationPct;
        private BigDecimal overdueBalance;
    }

    @Data
    @Builder
    public static class CustomerAnalyticsDto {
        private LocalDate asOfDate;
        private int totalCustomers;
        private int activeCustomersInPeriod;
        private int repeatCustomers;
        private int atRiskOrDormantCustomers;
        private BigDecimal totalReceivables;
        private BigDecimal totalOverdueReceivables;
        private Map<String, Long> segmentCounts;
        private Map<String, BigDecimal> creditAgingBuckets;
        private List<CustomerSegmentSummaryDto> topCustomers;
        private List<CustomerSegmentSummaryDto> customers;
    }

    @Data
    @Builder
    public static class SupplierScorecardSummaryDto {
        private Long supplierId;
        private String supplierName;
        private String farmName;
        private int observationCount;
        private boolean hasSufficientObservations;
        private BigDecimal totalSpend;
        private BigDecimal acceptedQtyKg;
        private BigDecimal rejectedQtyKg;
        private BigDecimal qualityScore;
        private BigDecimal deliveryScore;
        private BigDecimal priceScore;
        private BigDecimal fulfillmentScore;
        private BigDecimal weightedOverallScore;
        private String performanceTier;
        private BigDecimal wastageCostImpact;
    }

    @Data
    @Builder
    public static class SupplierAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private int totalApprovedSuppliers;
        private int totalPurchaseOrders;
        private BigDecimal totalProcurementSpend;
        private BigDecimal avgOnTimeDeliveryPct;
        private BigDecimal avgQualityScore;
        private List<SupplierScorecardSummaryDto> scorecards;
    }

    @Data
    @Builder
    public static class FinancialAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private BigDecimal grossSalesRevenue;
        private BigDecimal discountsAndReturns;
        private BigDecimal netRevenue;
        private BigDecimal cogsAmount;
        private BigDecimal grossProfit;
        private BigDecimal grossMarginPct;
        private BigDecimal operatingExpenses;
        private BigDecimal wastageLoss;
        private BigDecimal netProfit;
        private BigDecimal netMarginPct;
        private BigDecimal gstCollected;
        private BigDecimal paymentCollectedTotal;
        private BigDecimal cashInflowVsProfitGap;
        private BigDecimal totalSupplierPurchases;
        private BigDecimal outstandingReceivables;
        private BigDecimal outstandingPayables;
        private Map<String, BigDecimal> expenseByCategory;
        private List<DailyTrendPoint> dailyFinancialTrend;
        private String gstDisclaimer;
    }

    @Data
    @Builder
    public static class PaymentAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private int totalPaymentAttempts;
        private int successfulPayments;
        private int failedPayments;
        private BigDecimal successRatePct;
        private BigDecimal onlineCollectedAmount;
        private BigDecimal codCollectedAmount;
        private BigDecimal creditCollectedAmount;
        private BigDecimal totalRefundsProcessed;
        private Map<String, Long> methodCounts;
        private Map<String, BigDecimal> methodAmounts;
        private Map<String, Long> failureReasons;
    }

    @Data
    @Builder
    public static class DeliveryAnalyticsDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private int totalDeliveries;
        private int deliveredCount;
        private int failedCount;
        private int inTransitCount;
        private BigDecimal onTimeRatePct;
        private BigDecimal otpVerificationRatePct;
        private BigDecimal avgDeliveryMinutes;
        private BigDecimal totalCodCollected;
        private BigDecimal totalCodSettled;
        private BigDecimal pendingCodSettlement;
        private List<DeliveryPartnerStatDto> partnerStats;
    }

    @Data
    @Builder
    public static class DeliveryPartnerStatDto {
        private Long partnerId;
        private String partnerName;
        private String vehicleType;
        private int deliveredCount;
        private int failedCount;
        private BigDecimal onTimeRatePct;
        private BigDecimal codPendingAmount;
        private BigDecimal avgMinutes;
    }

    @Data
    @Builder
    public static class CustomerSelfAnalyticsDto {
        private String businessName;
        private int totalOrders;
        private BigDecimal totalSpend;
        private BigDecimal totalVolumeKg;
        private BigDecimal averageOrderValue;
        private BigDecimal bulkSavingsEstimated;
        private BigDecimal creditLimit;
        private BigDecimal creditUsed;
        private BigDecimal availableCredit;
        private List<CategoryBreakdownPoint> topCategories;
        private List<DailyTrendPoint> monthlySpendTrend;
    }

    @Data
    @Builder
    public static class DeliveryPartnerSelfAnalyticsDto {
        private String partnerName;
        private int assignedDeliveries;
        private int completedDeliveries;
        private int failedDeliveries;
        private BigDecimal onTimeRatePct;
        private BigDecimal otpVerifiedPct;
        private BigDecimal codCollectedTotal;
        private BigDecimal codSettledTotal;
        private BigDecimal codPendingTotal;
    }

    @Data
    @Builder
    public static class RecommendationItemDto {
        private Long productId;
        private String productName;
        private String sku;
        private String categoryName;
        private BigDecimal currentPrice;
        private BigDecimal minimumOrderQuantity;
        private String sellingUnit;
        private BigDecimal availableStockKg;
        private String reason;
        private BigDecimal confidenceScore;
    }
}
