package com.freshbulk.reporting.service;

import com.freshbulk.analytics.service.*;
import com.freshbulk.enums.ReportType;
import org.springframework.security.access.AccessDeniedException;
import com.freshbulk.forecasting.service.DemandForecastService;
import com.freshbulk.intelligence.service.InventoryRiskService;
import com.freshbulk.repository.BusinessExpenseRepository;
import com.freshbulk.repository.RefundRepository;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Assembles structured report tabular datasets cleanly from verified Phase 7–9 analytics services.
 */
@Service
@RequiredArgsConstructor
public class ReportDataAssemblerService {

    private final ExecutiveDashboardService executiveDashboardService;
    private final SalesAnalyticsService salesAnalyticsService;
    private final ProductAnalyticsService productAnalyticsService;
    private final InventoryAnalyticsService inventoryAnalyticsService;
    private final InventoryRiskService inventoryRiskService;
    private final WastageAnalyticsService wastageAnalyticsService;
    private final CustomerAnalyticsService customerAnalyticsService;
    private final SupplierAnalyticsService supplierAnalyticsService;
    private final FinancialAnalyticsService financialAnalyticsService;
    private final PaymentAnalyticsService paymentAnalyticsService;
    private final DeliveryAnalyticsService deliveryAnalyticsService;
    private final DemandForecastService demandForecastService;
    private final BusinessExpenseRepository expenseRepository;
    private final RefundRepository refundRepository;
    private final BusinessSettingsService settingsService;

    public record ReportDataset(String title, String subtitle, List<String> headers, List<List<Object>> rows, String disclaimer) {}

    @Transactional(readOnly = true)
    public ReportDataset assemble(ReportType type, LocalDate fromDate, LocalDate toDate, boolean enforceCallerPermission) {
        LocalDate end = toDate != null ? toDate : LocalDate.now(settingsService.getConfiguredZone());
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        String subtitle = "Period: " + start + " to " + end + " (INR / KG)";
        String defaultDisclaimer = "Internal operational analytics from live freshbulk_db records.";

        if (enforceCallerPermission && (type == ReportType.PROFIT_AND_LOSS_STATEMENT || type == ReportType.GST_TAX_SUMMARY_REPORT)) {
            if (!SecurityUtils.hasRole("SUPER_ADMIN") && !SecurityUtils.hasAuthority("PERM_EXPORT_FINANCIAL_REPORTS")) {
                throw new AccessDeniedException("EXPORT_FINANCIAL_REPORTS permission is required for sensitive financial exports.");
            }
        }

        return switch (type) {
            case DAILY_SALES_SUMMARY, MONTHLY_SALES_REPORT -> {
                var s = salesAnalyticsService.getSalesAnalytics(start, end);
                List<List<Object>> rows = new ArrayList<>();
                for (var pt : s.getDailyTrend()) {
                    rows.add(List.of(pt.getDate().toString(), pt.getOrderCount(), pt.getVolumeKg(), pt.getGrossSales(), pt.getNetSales()));
                }
                yield new ReportDataset("Sales Summary Report", subtitle,
                        List.of("Date", "Orders", "Volume (KG)", "Gross Sales (INR)", "Net Sales (INR)"),
                        rows, defaultDisclaimer);
            }
            case PRODUCT_PERFORMANCE_REPORT -> {
                var p = productAnalyticsService.getProductAnalytics(start, end);
                List<List<Object>> rows = new ArrayList<>();
                for (var item : p.getAllProducts()) {
                    rows.add(List.of(item.getSku(), item.getProductName(), item.getCategoryName(),
                            item.getSoldQuantityKg(), item.getNetRevenue(), item.getGrossProfit(),
                            item.getWastageQtyKg(), item.getVelocityClass()));
                }
                yield new ReportDataset("Product Performance Report", subtitle,
                        List.of("SKU", "Product", "Category", "Sold (KG)", "Net Revenue", "Gross Profit", "Wastage (KG)", "Velocity"),
                        rows, defaultDisclaimer);
            }
            case INVENTORY_STOCK_VALUATION_REPORT -> {
                var inv = inventoryAnalyticsService.getInventoryAnalytics();
                var pa = productAnalyticsService.getProductAnalytics(start, end);
                List<List<Object>> rows = new ArrayList<>();
                for (var item : pa.getAllProducts()) {
                    rows.add(List.of(item.getSku(), item.getProductName(), item.getAvailableStockKg(), item.getStockTurnoverRatio(), item.getVelocityClass()));
                }
                yield new ReportDataset("Inventory Stock & Valuation Report",
                        "As of: " + inv.getAsOfDate() + " | Valuation: Rs. " + inv.getTotalStockValuation(),
                        List.of("SKU", "Product", "Available Stock (KG)", "Turnover Ratio", "Velocity Class"),
                        rows, defaultDisclaimer);
            }
            case LOW_STOCK_AND_EXPIRY_RISK_REPORT -> {
                var risks = inventoryRiskService.assessBatchRisks();
                List<List<Object>> rows = new ArrayList<>();
                for (var r : risks) {
                    rows.add(List.of(r.getBatchNumber(), r.getProductName(), r.getAvailableQtyKg(),
                            r.getDaysRemainingToExpiry(), r.getAtRiskQtyKg(), r.getAtRiskValue(), r.getRiskLevel()));
                }
                yield new ReportDataset("Low Stock & Expiry Risk Report", subtitle,
                        List.of("Batch #", "Product", "Avail (KG)", "Days Left", "At-Risk (KG)", "At-Risk Value", "Risk Level"),
                        rows, defaultDisclaimer);
            }
            case WASTAGE_REPORT -> {
                var w = wastageAnalyticsService.getWastageAnalytics(start, end);
                List<List<Object>> rows = new ArrayList<>();
                for (var item : w.getByProduct()) {
                    rows.add(List.of(item.getKey(), item.getIncidentCount(), item.getQtyKg(), item.getCostImpact()));
                }
                yield new ReportDataset("Wastage & Spoilage Report", subtitle,
                        List.of("Product", "Incidents", "Wasted Qty (KG)", "Estimated Cost (INR)"),
                        rows, defaultDisclaimer);
            }
            case CUSTOMER_SALES_AND_CREDIT_AGING_REPORT -> {
                var c = customerAnalyticsService.getCustomerAnalytics(false);
                List<List<Object>> rows = new ArrayList<>();
                for (var item : c.getCustomers()) {
                    rows.add(List.of(item.getBusinessName(), item.getBusinessType(), item.getRfmSegment(),
                            item.getFrequencyOrders(), item.getMonetarySpend(), item.getCreditLimit(),
                            item.getCreditUsed(), item.getOverdueBalance()));
                }
                yield new ReportDataset("Customer Sales & Credit Aging Report", subtitle,
                        List.of("Business Name", "Type", "RFM Segment", "Orders", "Spend (INR)", "Credit Limit", "Credit Used", "Overdue"),
                        rows, defaultDisclaimer);
            }
            case SUPPLIER_PURCHASE_AND_PERFORMANCE_REPORT -> {
                var s = supplierAnalyticsService.getSupplierAnalytics(start, end, false);
                List<List<Object>> rows = new ArrayList<>();
                for (var sc : s.getScorecards()) {
                    rows.add(List.of(sc.getSupplierName(), sc.getObservationCount(), sc.getQualityScore(),
                            sc.getDeliveryScore(), sc.getFulfillmentScore(), sc.getWeightedOverallScore(), sc.getPerformanceTier()));
                }
                yield new ReportDataset("Supplier Performance Report", subtitle,
                        List.of("Supplier", "Observations", "Quality", "Delivery", "Fulfillment", "Overall Score", "Tier"),
                        rows, defaultDisclaimer);
            }
            case PROFIT_AND_LOSS_STATEMENT, GST_TAX_SUMMARY_REPORT -> {
                var fin = financialAnalyticsService.getFinancialAnalytics(start, end);
                List<List<Object>> rows = List.of(
                        List.of("Gross Sales Revenue", fin.getGrossSalesRevenue()),
                        List.of("Discounts & Returns", fin.getDiscountsAndReturns()),
                        List.of("Net Sales Revenue", fin.getNetRevenue()),
                        List.of("Cost of Goods Sold (COGS)", fin.getCogsAmount()),
                        List.of("Gross Profit", fin.getGrossProfit()),
                        List.of("Operating Expenses", fin.getOperatingExpenses()),
                        List.of("Approved Wastage Loss", fin.getWastageLoss()),
                        List.of("Net Operating Profit", fin.getNetProfit()),
                        List.of("GST Tax Collected (Separated)", fin.getGstCollected()),
                        List.of("Online Payments Collected", fin.getPaymentCollectedTotal()),
                        List.of("Supplier Purchases", fin.getTotalSupplierPurchases())
                );
                yield new ReportDataset(type == ReportType.GST_TAX_SUMMARY_REPORT ? "GST & Tax Summary Report" : "Profit & Loss Statement",
                        subtitle, List.of("Financial Line Item", "Amount (INR)"), rows, fin.getGstDisclaimer());
            }
            case EXPENSE_REPORT -> {
                List<List<Object>> rows = new ArrayList<>();
                for (var e : expenseRepository.findAll()) {
                    if (e.getExpenseDate() != null && !e.getExpenseDate().isBefore(start) && !e.getExpenseDate().isAfter(end)) {
                        rows.add(List.of(e.getExpenseReference(), e.getExpenseDate().toString(),
                                e.getCategory() != null ? e.getCategory().getName() : "General",
                                e.getAmount(), e.getApprovalStatus().name()));
                    }
                }
                yield new ReportDataset("Operating Expense Report", subtitle,
                        List.of("Reference", "Date", "Category", "Amount (INR)", "Status"), rows, defaultDisclaimer);
            }
            case PAYMENT_COLLECTION_AND_RECONCILIATION_REPORT -> {
                var pay = paymentAnalyticsService.getPaymentAnalytics(start, end);
                List<List<Object>> rows = List.of(
                        List.of("Total Payment Attempts", pay.getTotalPaymentAttempts()),
                        List.of("Successful Captures", pay.getSuccessfulPayments()),
                        List.of("Failed / Expired", pay.getFailedPayments()),
                        List.of("Success Rate (%)", pay.getSuccessRatePct()),
                        List.of("Online Collected (INR)", pay.getOnlineCollectedAmount()),
                        List.of("COD Collected (INR)", pay.getCodCollectedAmount()),
                        List.of("Approved Credit (INR)", pay.getCreditCollectedAmount()),
                        List.of("Refunds Processed (INR)", pay.getTotalRefundsProcessed())
                );
                yield new ReportDataset("Payment Collection & Reconciliation Report", subtitle,
                        List.of("Payment Metric", "Value"), rows, defaultDisclaimer);
            }
            case REFUND_REPORT -> {
                List<List<Object>> rows = new ArrayList<>();
                for (var r : refundRepository.findAll()) {
                    rows.add(List.of(r.getRefundNumber(), r.getOrder() != null ? r.getOrder().getOrderNumber() : "-",
                            r.getAmount(), r.getStatus().name(), r.getCreatedAt().toString()));
                }
                yield new ReportDataset("Refund Report", subtitle,
                        List.of("Refund Ref", "Order #", "Amount (INR)", "Status", "Created At"), rows, defaultDisclaimer);
            }
            case DELIVERY_PERFORMANCE_REPORT, COD_SETTLEMENT_REPORT -> {
                var d = deliveryAnalyticsService.getDeliveryAnalytics(start, end);
                List<List<Object>> rows = new ArrayList<>();
                for (var ps : d.getPartnerStats()) {
                    rows.add(List.of(ps.getPartnerName(), ps.getVehicleType(), ps.getDeliveredCount(),
                            ps.getFailedCount(), ps.getOnTimeRatePct(), ps.getAvgMinutes(), ps.getCodPendingAmount()));
                }
                yield new ReportDataset(type == ReportType.COD_SETTLEMENT_REPORT ? "COD Settlement Report" : "Delivery Performance Report",
                        subtitle,
                        List.of("Partner", "Vehicle", "Delivered", "Failed", "On-Time %", "Avg Mins", "Pending COD (INR)"),
                        rows, defaultDisclaimer);
            }
            case DEMAND_FORECAST_REPORT -> {
                var df = demandForecastService.getLatestDemandForecasts(7);
                List<List<Object>> rows = new ArrayList<>();
                for (var f : df.getForecasts()) {
                    rows.add(List.of(f.getSku(), f.getProductName(), f.getTargetDate().toString(),
                            f.getModelName(), f.getPredictedQuantityKg(), f.getDataQuality(), f.getStatusMessage()));
                }
                yield new ReportDataset("Demand Forecast Report", subtitle,
                        List.of("SKU", "Product", "Target Date", "Model", "Predicted (KG)", "Data Quality", "Notes"),
                        rows, "Statistical forecast guidance only — no auto-POs executed.");
            }
            case EXECUTIVE_DAILY_DIGEST -> {
                var ex = executiveDashboardService.getExecutiveDashboard("TODAY", start, end);
                List<List<Object>> rows = List.of(
                        List.of("Gross Sales (INR)", ex.getGrossSales()),
                        List.of("Net Sales (INR)", ex.getNetSales()),
                        List.of("Gross Profit (INR)", ex.getGrossProfit()),
                        List.of("Net Profit (INR)", ex.getNetProfit()),
                        List.of("Total Orders", ex.getTotalOrders()),
                        List.of("Low Stock SKUs", ex.getLowStockSkus()),
                        List.of("Out of Stock SKUs", ex.getOutOfStockSkus()),
                        List.of("Expiring Batches (3d)", ex.getExpiringSoonBatches()),
                        List.of("Pending COD Settlement (INR)", ex.getPendingCodSettlementAmount()),
                        List.of("Open Smart Alerts", ex.getOpenSmartAlerts())
                );
                yield new ReportDataset("Executive Daily Digest", subtitle,
                        List.of("Executive KPI", "Current Value"), rows, defaultDisclaimer);
            }
        };
    }
}
