package com.freshbulk.analytics.service;

import com.freshbulk.entity.*;
import com.freshbulk.repository.*;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Periodically builds read-optimized analytics snapshots with idempotent run tracking.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsAggregationScheduler {

    private final ExecutiveDashboardService executiveDashboardService;
    private final InventoryAnalyticsService inventoryAnalyticsService;
    private final WastageAnalyticsService wastageAnalyticsService;
    private final FinancialAnalyticsService financialAnalyticsService;
    private final CustomerAnalyticsService customerAnalyticsService;
    private final SupplierAnalyticsService supplierAnalyticsService;
    private final AnalyticsDailySalesRepository dailySalesRepository;
    private final AnalyticsDailyInventoryRepository dailyInventoryRepository;
    private final AnalyticsDailyFinancialsRepository dailyFinancialsRepository;
    private final AnalyticsJobHistoryRepository jobHistoryRepository;
    private final BusinessSettingsService settingsService;

    @Scheduled(cron = "${app.analytics.aggregation-cron:0 */30 * * * *}")
    public void scheduledAggregation() {
        runDailyAggregation(null);
    }

    @Transactional
    public AnalyticsJobHistory runDailyAggregation(Long triggeredBy) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);
        String runKey = "AGG_" + today + "_" + UUID.randomUUID().toString().substring(0, 8);
        Instant start = Instant.now();

        AnalyticsJobHistory history = AnalyticsJobHistory.builder()
                .jobName("DAILY_BI_AGGREGATION")
                .runKey(runKey)
                .jobStatus("RUNNING")
                .triggeredBy(triggeredBy)
                .startedAt(start)
                .build();
        history = jobHistoryRepository.save(history);

        try {
            var exec = executiveDashboardService.getExecutiveDashboard("TODAY", today, today);
            AnalyticsDailySales ads = dailySalesRepository.findByMetricDate(today)
                    .orElseGet(() -> AnalyticsDailySales.builder().metricDate(today).build());
            ads.setTotalOrders(exec.getTotalOrders());
            ads.setCompletedOrders(exec.getCompletedOrders());
            ads.setCancelledOrders(exec.getCancelledOrders());
            ads.setGrossSales(exec.getGrossSales());
            ads.setNetSales(exec.getNetSales());
            ads.setTaxCollected(exec.getGstCollected());
            ads.setAverageOrderValue(exec.getAverageOrderValue());
            ads.setActiveBuyingCustomers(exec.getActiveBuyingCustomers());
            ads.setComputedAt(Instant.now());
            dailySalesRepository.save(ads);

            var inv = inventoryAnalyticsService.getInventoryAnalytics();
            var wastage = wastageAnalyticsService.getWastageAnalytics(today, today);
            AnalyticsDailyInventory adi = dailyInventoryRepository.findByMetricDate(today)
                    .orElseGet(() -> AnalyticsDailyInventory.builder().metricDate(today).build());
            adi.setTotalSkus(inv.getTotalSkus());
            adi.setInStockSkus(inv.getInStockSkus());
            adi.setLowStockSkus(inv.getLowStockSkus());
            adi.setOutOfStockSkus(inv.getOutOfStockSkus());
            adi.setExpiringSoonBatches(inv.getExpiringWithin3DaysCount());
            adi.setExpiredBatches(inv.getExpiredBatchesCount());
            adi.setTotalAvailableQtyKg(inv.getTotalAvailableQtyKg());
            adi.setTotalReservedQtyKg(inv.getTotalReservedQtyKg());
            adi.setStockValuationAmount(inv.getTotalStockValuation());
            adi.setDailyWastageQtyKg(wastage.getTotalWastageQtyKg());
            adi.setDailyWastageCost(wastage.getTotalWastageCost());
            adi.setTurnoverRatio(inv.getWeightedTurnoverRatio());
            adi.setComputedAt(Instant.now());
            dailyInventoryRepository.save(adi);

            var fin = financialAnalyticsService.getFinancialAnalytics(today, today);
            AnalyticsDailyFinancials adf = dailyFinancialsRepository.findByMetricDate(today)
                    .orElseGet(() -> AnalyticsDailyFinancials.builder().metricDate(today).build());
            adf.setGrossRevenue(fin.getGrossSalesRevenue());
            adf.setNetRevenue(fin.getNetRevenue());
            adf.setCogsAmount(fin.getCogsAmount());
            adf.setGrossProfit(fin.getGrossProfit());
            adf.setOperatingExpenses(fin.getOperatingExpenses());
            adf.setWastageLoss(fin.getWastageLoss());
            adf.setNetProfit(fin.getNetProfit());
            adf.setGstCollected(fin.getGstCollected());
            adf.setPaymentCollectedTotal(fin.getPaymentCollectedTotal());
            adf.setSupplierPurchasesAmount(fin.getTotalSupplierPurchases());
            adf.setOutstandingReceivables(fin.getOutstandingReceivables());
            adf.setOutstandingPayables(fin.getOutstandingPayables());
            adf.setComputedAt(Instant.now());
            dailyFinancialsRepository.save(adf);

            var cust = customerAnalyticsService.getCustomerAnalytics(true);
            var supp = supplierAnalyticsService.getSupplierAnalytics(today.minusDays(89), today, true);

            int processed = 3 + cust.getTotalCustomers() + supp.getTotalApprovedSuppliers();
            history.setJobStatus("SUCCESS");
            history.setRecordsProcessed(processed);
            history.setCompletedAt(Instant.now());
            history.setDurationMs(Instant.now().toEpochMilli() - start.toEpochMilli());
            history.setSummaryMessage("Aggregated sales, inventory, financials, RFM segments & supplier scorecards.");
        } catch (Exception ex) {
            log.error("Analytics daily aggregation failed: {}", ex.getMessage());
            history.setJobStatus("FAILED");
            history.setCompletedAt(Instant.now());
            history.setDurationMs(Instant.now().toEpochMilli() - start.toEpochMilli());
            history.setErrorMessage(ex.getMessage());
        }
        return jobHistoryRepository.save(history);
    }

    @Transactional(readOnly = true)
    public List<AnalyticsJobHistory> getRecentJobs() {
        return jobHistoryRepository.findTop50ByOrderByStartedAtDesc();
    }
}
