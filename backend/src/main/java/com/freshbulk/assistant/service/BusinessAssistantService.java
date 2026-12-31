package com.freshbulk.assistant.service;

import com.freshbulk.analytics.service.*;
import com.freshbulk.assistant.dto.AssistantDtos;
import com.freshbulk.assistant.service.IntentRecognitionService.AssistantIntent;
import com.freshbulk.config.AnalyticsProperties;
import org.springframework.security.access.AccessDeniedException;
import com.freshbulk.forecasting.service.DemandForecastService;
import com.freshbulk.intelligence.service.InventoryRiskService;
import com.freshbulk.intelligence.service.SmartAlertService;
import com.freshbulk.intelligence.service.SmartReplenishmentService;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/**
 * Strictly read-only allowlisted business intelligence assistant.
 * Enforces user RBAC on every domain, blocks raw SQL/mutations, and reports only live DB metrics.
 */
@Service
@RequiredArgsConstructor
public class BusinessAssistantService {

    private final IntentRecognitionService intentService;
    private final ExecutiveDashboardService executiveDashboardService;
    private final SalesAnalyticsService salesAnalyticsService;
    private final ProductAnalyticsService productAnalyticsService;
    private final InventoryAnalyticsService inventoryAnalyticsService;
    private final WastageAnalyticsService wastageAnalyticsService;
    private final CustomerAnalyticsService customerAnalyticsService;
    private final SupplierAnalyticsService supplierAnalyticsService;
    private final FinancialAnalyticsService financialAnalyticsService;
    private final DeliveryAnalyticsService deliveryAnalyticsService;
    private final DemandForecastService demandForecastService;
    private final SmartReplenishmentService replenishmentService;
    private final InventoryRiskService inventoryRiskService;
    private final SmartAlertService smartAlertService;
    private final BusinessSettingsService settingsService;
    private final AnalyticsProperties analyticsProperties;

    @Transactional(readOnly = true)
    public AssistantDtos.AssistantResponseDto answerQuery(AssistantDtos.AssistantQueryRequest req) {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        LocalDate to = req.getToDate() != null ? req.getToDate() : today;
        LocalDate from = req.getFromDate() != null ? req.getFromDate() : to.minusDays(29);

        if (intentService.isSuspiciousMutationOrSqlInjection(req.getQuestion())) {
            return AssistantDtos.AssistantResponseDto.builder()
                    .recognizedIntent("BLOCKED_UNSAFE_INPUT")
                    .answerSummary("Blocked unsafe input: the Business Assistant is strictly read-only and does not execute SQL queries, mutations, or system commands.")
                    .dataSource("Security Guardrail")
                    .fromDate(from)
                    .toDate(to)
                    .keyMetrics(Map.of("readOnlyMode", true))
                    .tableRows(List.of())
                    .disclaimer("Read-only allowlisted BI assistant (External AI disabled: " + !analyticsProperties.isAiAssistantEnabled() + ").")
                    .readOnlyVerified(true)
                    .build();
        }

        IntentRecognitionService.AssistantIntent intent = intentService.classify(req.getQuestion());
        return switch (intent) {
            case PROFIT_AND_LOSS -> {
                requirePerm("VIEW_FINANCIAL_ANALYTICS");
                var fin = financialAnalyticsService.getFinancialAnalytics(from, to);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("Net Revenue: Rs. %s | Gross Profit: Rs. %s (%s%%) | Net Profit: Rs. %s | Operating Expenses: Rs. %s | Wastage Loss: Rs. %s.",
                                fin.getNetRevenue(), fin.getGrossProfit(), fin.getGrossMarginPct(), fin.getNetProfit(), fin.getOperatingExpenses(), fin.getWastageLoss()))
                        .dataSource("Profit & Loss Aggregation (orders, expenses, wastage_records)")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of(
                                "netRevenue", fin.getNetRevenue(),
                                "grossProfit", fin.getGrossProfit(),
                                "netProfit", fin.getNetProfit(),
                                "gstCollected", fin.getGstCollected(),
                                "operatingExpenses", fin.getOperatingExpenses()))
                        .tableRows(List.of())
                        .disclaimer(fin.getGstDisclaimer())
                        .readOnlyVerified(true)
                        .build();
            }
            case WASTAGE_ANALYSIS -> {
                requirePerm("VIEW_INVENTORY_ANALYTICS");
                var w = wastageAnalyticsService.getWastageAnalytics(from, to);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("Approved wastage in period: %s kg costing Rs. %s (%s%% of total volume moved across %d incident(s)).",
                                w.getTotalWastageQtyKg(), w.getTotalWastageCost(), w.getWastagePctOfStockMoved(), w.getTotalWastageRecords()))
                        .dataSource("wastage_records + orders")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of("wastageQtyKg", w.getTotalWastageQtyKg(), "wastageCost", w.getTotalWastageCost(), "wastagePct", w.getWastagePctOfStockMoved()))
                        .tableRows(w.getByProduct().stream().limit(5).map(p -> Map.<String, Object>of(
                                "product", p.getKey(), "qtyKg", p.getQtyKg(), "costImpact", p.getCostImpact(), "incidents", p.getIncidentCount())).toList())
                        .disclaimer("Figures reflect approved wastage records only.")
                        .readOnlyVerified(true)
                        .build();
            }
            case INVENTORY_RISK -> {
                requirePerm("VIEW_INVENTORY_ANALYTICS");
                var inv = inventoryAnalyticsService.getInventoryAnalytics();
                var risks = inventoryRiskService.getLatestRisks();
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("Inventory status: %d in-stock, %d low-stock, %d out-of-stock SKUs, and %d batches expiring within 3 days (Stock Valuation: Rs. %s).",
                                inv.getInStockSkus(), inv.getLowStockSkus(), inv.getOutOfStockSkus(), inv.getExpiringWithin3DaysCount(), inv.getTotalStockValuation()))
                        .dataSource("inventory_batches + inventory_risk_records")
                        .fromDate(today).toDate(today)
                        .keyMetrics(Map.of("lowStockSkus", inv.getLowStockSkus(), "outOfStockSkus", inv.getOutOfStockSkus(), "expiringSoon3d", inv.getExpiringWithin3DaysCount(), "valuation", inv.getTotalStockValuation()))
                        .tableRows(risks.stream().limit(5).map(r -> Map.<String, Object>of(
                                "product", r.getProductName(), "batch", r.getBatchNumber(), "daysLeft", r.getDaysRemainingToExpiry(), "atRiskKg", r.getAtRiskQtyKg(), "riskLevel", r.getRiskLevel())).toList())
                        .disclaimer("Real-time FEFO batch inventory snapshot.")
                        .readOnlyVerified(true)
                        .build();
            }
            case TOP_PRODUCTS -> {
                requirePerm("VIEW_SALES_ANALYTICS");
                var pa = productAnalyticsService.getProductAnalytics(from, to);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("Evaluated %d active SKUs: %d fast-moving, %d slow-moving, %d dead-stock.",
                                pa.getTotalActiveProducts(), pa.getFastMovingCount(), pa.getSlowMovingCount(), pa.getDeadStockCount()))
                        .dataSource("order_items + products")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of("fastMoving", pa.getFastMovingCount(), "slowMoving", pa.getSlowMovingCount(), "deadStock", pa.getDeadStockCount()))
                        .tableRows(pa.getTopRevenueProducts().stream().limit(5).map(p -> Map.<String, Object>of(
                                "product", p.getProductName(), "soldKg", p.getSoldQuantityKg(), "netRevenue", p.getNetRevenue(), "marginPct", p.getGrossMarginPct())).toList())
                        .disclaimer("All product volumes are normalized to kilograms.")
                        .readOnlyVerified(true)
                        .build();
            }
            case CUSTOMER_CREDIT_AND_RFM -> {
                requirePerm("VIEW_CUSTOMER_ANALYTICS");
                var ca = customerAnalyticsService.getCustomerAnalytics(false);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("%d registered wholesale buyers (%d active last 30d). Total credit receivables: Rs. %s (Overdue: Rs. %s).",
                                ca.getTotalCustomers(), ca.getActiveCustomersInPeriod(), ca.getTotalReceivables(), ca.getTotalOverdueReceivables()))
                        .dataSource("customer_profiles + customer_ledger_entries")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of("totalCustomers", ca.getTotalCustomers(), "totalReceivables", ca.getTotalReceivables(), "overdueReceivables", ca.getTotalOverdueReceivables()))
                        .tableRows(ca.getTopCustomers().stream().limit(5).map(c -> Map.<String, Object>of(
                                "businessName", c.getBusinessName(), "segment", c.getRfmSegment(), "spend", c.getMonetarySpend(), "overdue", c.getOverdueBalance())).toList())
                        .disclaimer("RFM analytics are advisory and never auto-suspend customer credit.")
                        .readOnlyVerified(true)
                        .build();
            }
            case SUPPLIER_PERFORMANCE -> {
                requirePerm("VIEW_SUPPLIER_ANALYTICS");
                var sa = supplierAnalyticsService.getSupplierAnalytics(from, to, false);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("%d approved suppliers across %d purchase orders (Total spend: Rs. %s, Avg Quality Score: %s, On-Time Delivery: %s%%).",
                                sa.getTotalApprovedSuppliers(), sa.getTotalPurchaseOrders(), sa.getTotalProcurementSpend(), sa.getAvgQualityScore(), sa.getAvgOnTimeDeliveryPct()))
                        .dataSource("supplier_profiles + goods_receipts + purchase_orders")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of("approvedSuppliers", sa.getTotalApprovedSuppliers(), "avgQualityScore", sa.getAvgQualityScore(), "avgOnTimePct", sa.getAvgOnTimeDeliveryPct()))
                        .tableRows(sa.getScorecards().stream().limit(5).map(s -> Map.<String, Object>of(
                                "supplier", s.getSupplierName(), "score", s.getWeightedOverallScore(), "tier", s.getPerformanceTier(), "observations", s.getObservationCount())).toList())
                        .disclaimer("Scores incorporate observation sample counts.")
                        .readOnlyVerified(true)
                        .build();
            }
            case DELIVERY_AND_COD -> {
                requirePerm("VIEW_DELIVERY_ANALYTICS");
                var da = deliveryAnalyticsService.getDeliveryAnalytics(from, to);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("%d deliveries tracked (%d delivered, %d failed). On-Time Rate: %s%% | Pending COD Settlement: Rs. %s.",
                                da.getTotalDeliveries(), da.getDeliveredCount(), da.getFailedCount(), da.getOnTimeRatePct(), da.getPendingCodSettlement()))
                        .dataSource("deliveries + cod_collections + cod_settlements")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of("delivered", da.getDeliveredCount(), "onTimePct", da.getOnTimeRatePct(), "pendingCod", da.getPendingCodSettlement()))
                        .tableRows(da.getPartnerStats().stream().limit(5).map(p -> Map.<String, Object>of(
                                "partner", p.getPartnerName(), "delivered", p.getDeliveredCount(), "onTimePct", p.getOnTimeRatePct(), "codPending", p.getCodPendingAmount())).toList())
                        .disclaimer("Real-time delivery fulfillment & COD reconciliation state.")
                        .readOnlyVerified(true)
                        .build();
            }
            case DEMAND_FORECAST -> {
                requirePerm("VIEW_FORECASTS");
                var df = demandForecastService.getLatestDemandForecasts(7);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("Loaded %d demand forecast records for %d-day horizon (products with insufficient history are explicitly flagged).",
                                df.getForecasts().size(), df.getHorizonDays()))
                        .dataSource("demand_forecasts + forecast_evaluations")
                        .fromDate(today).toDate(today.plusDays(7))
                        .keyMetrics(Map.of("forecastRecords", df.getForecasts().size(), "horizonDays", df.getHorizonDays()))
                        .tableRows(df.getForecasts().stream().limit(5).map(f -> Map.<String, Object>of(
                                "product", f.getProductName(), "model", f.getModelName(), "predictedKg", f.getPredictedQuantityKg(), "dataQuality", f.getDataQuality())).toList())
                        .disclaimer("Statistical forecasts only; manual verification required before procurement.")
                        .readOnlyVerified(true)
                        .build();
            }
            case REPLENISHMENT_QUEUE -> {
                requirePerm("VIEW_INVENTORY_ANALYTICS");
                var recs = replenishmentService.getRecommendations();
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary("Found " + recs.size() + " smart replenishment recommendation(s). Approval is always required before converting into a Draft Purchase Order.")
                        .dataSource("replenishment_recommendations")
                        .fromDate(today).toDate(today)
                        .keyMetrics(Map.of("recommendations", recs.size()))
                        .tableRows(recs.stream().limit(5).map(r -> Map.<String, Object>of(
                                "code", r.getRecommendationCode(), "product", r.getProductName(), "suggestedKg", r.getSuggestedOrderQtyKg(), "urgency", r.getUrgencyLevel(), "status", r.getStatus())).toList())
                        .disclaimer("Zero-auto-PO guardrail active.")
                        .readOnlyVerified(true)
                        .build();
            }
            case SMART_ALERTS -> {
                requirePerm("MANAGE_SMART_ALERTS");
                var alerts = smartAlertService.getAlerts(null);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary("There are " + alerts.size() + " smart business intelligence alert(s) tracked.")
                        .dataSource("smart_alerts + business_anomalies")
                        .fromDate(today).toDate(today)
                        .keyMetrics(Map.of("alertCount", alerts.size()))
                        .tableRows(alerts.stream().limit(5).map(a -> Map.<String, Object>of(
                                "code", a.getAlertCode(), "severity", a.getSeverity(), "title", a.getTitle(), "status", a.getStatus())).toList())
                        .disclaimer("Alert cooldown deduplication enabled.")
                        .readOnlyVerified(true)
                        .build();
            }
            case SALES_SUMMARY -> {
                requirePerm("VIEW_SALES_ANALYTICS");
                var sa = salesAnalyticsService.getSalesAnalytics(from, to);
                var exec = executiveDashboardService.getExecutiveDashboard("TODAY", null, null);
                yield AssistantDtos.AssistantResponseDto.builder()
                        .recognizedIntent(intent.name())
                        .answerSummary(String.format("Period Net Sales: Rs. %s across %d orders (AOV: Rs. %s | Today Revenue: Rs. %s | Total Volume: %s kg).",
                                sa.getNetSales(), sa.getTotalOrders(), sa.getAverageOrderValue(), exec.getTodayRevenue(), sa.getTotalQuantityKg()))
                        .dataSource("orders + order_items")
                        .fromDate(from).toDate(to)
                        .keyMetrics(Map.of("netSales", sa.getNetSales(), "totalOrders", sa.getTotalOrders(), "aov", sa.getAverageOrderValue(), "todayRevenue", exec.getTodayRevenue()))
                        .tableRows(sa.getCategorySales().stream().limit(5).map(c -> Map.<String, Object>of(
                                "category", c.getCategoryName(), "revenue", c.getRevenue(), "volumeKg", c.getVolumeKg(), "sharePct", c.getSharePct())).toList())
                        .disclaimer("Live wholesale order aggregation.")
                        .readOnlyVerified(true)
                        .build();
            }
            default -> AssistantDtos.AssistantResponseDto.builder()
                    .recognizedIntent(AssistantIntent.UNKNOWN.name())
                    .answerSummary("Ask about wholesale sales, profit & loss, wastage, expiry risks, customer credit & RFM, supplier scorecards, delivery COD settlement, demand forecasts, or smart replenishment.")
                    .dataSource("Business Assistant Help")
                    .fromDate(from).toDate(to)
                    .keyMetrics(Map.of())
                    .tableRows(List.of())
                    .disclaimer("Allowlisted read-only assistant.")
                    .readOnlyVerified(true)
                    .build();
        };
    }

    public List<String> getSuggestedPrompts() {
        return List.of(
                "What were total sales, orders and average order value this month?",
                "Show profit and loss summary and operating expenses",
                "Which vegetables had the highest wastage and spoilage cost?",
                "Which batches have high expiry risk or low stock right now?",
                "Show customer credit receivables and top RFM segments",
                "How are suppliers performing on quality and on-time delivery?",
                "Show delivery SLA rate and pending COD settlement",
                "What does the 7-day demand forecast and replenishment queue say?"
        );
    }

    private void requirePerm(String authority) {
        String springAuth = authority.startsWith("PERM_") ? authority : "PERM_" + authority;
        if (!SecurityUtils.hasRole("SUPER_ADMIN") && !SecurityUtils.hasAuthority(springAuth)) {
            throw new AccessDeniedException("Missing permission for requested analytics domain: " + authority);
        }
    }
}
