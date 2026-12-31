package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.BusinessExpense;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.enums.ExpenseApprovalStatus;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.repository.*;
import com.freshbulk.service.BusinessSettingsService;
import com.freshbulk.service.ProfitCalculationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Provides strictly separated Revenue, COGS, Profit, GST Tax, Expense, and Cash Collection analytics.
 */
@Service
@RequiredArgsConstructor
public class FinancialAnalyticsService {

    private final ProfitCalculationService profitCalculationService;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final BusinessExpenseRepository expenseRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final CustomerLedgerEntryRepository customerLedgerRepository;
    private final SupplierLedgerEntryRepository supplierLedgerRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.FinancialAnalyticsDto getFinancialAnalytics(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);

        var pnl = profitCalculationService.calculateProfitAndLoss(start, end);
        Instant fromTs = start.atStartOfDay(zone).toInstant();
        Instant toTs = end.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);

        List<Order> orders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs);
        BigDecimal gstCollected = orders.stream()
                .filter(o -> o.getOrderStatus() != OrderStatus.CANCELLED && o.getOrderStatus() != OrderStatus.REJECTED)
                .map(Order::getTaxAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal onlineCaptured = paymentRepository.sumCapturedOnlineBetween(fromTs, toTs);
        if (onlineCaptured == null) onlineCaptured = BigDecimal.ZERO;

        List<BusinessExpense> postedExpenses = expenseRepository.findByApprovalStatusInAndExpenseDateBetween(
                List.of(ExpenseApprovalStatus.APPROVED, ExpenseApprovalStatus.RECORDED), start, end);
        Map<String, BigDecimal> expByCat = new LinkedHashMap<>();
        for (BusinessExpense e : postedExpenses) {
            String cat = e.getCategory() != null ? e.getCategory().getName() : "General";
            expByCat.merge(cat, e.getAmount(), BigDecimal::add);
        }

        BigDecimal supplierPurchases = purchaseOrderRepository.findByPurchaseDateBetweenOrderByPurchaseDateAsc(start, end).stream()
                .map(PurchaseOrder::getGrandTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal receivables = customerLedgerRepository.calculateTotalOutstandingReceivables();
        BigDecimal payables = supplierLedgerRepository.calculateTotalOutstandingPayables();
        BigDecimal netMarginPct = UnitNormalizationUtil.safeDividePct(pnl.getOperatingProfit(), pnl.getNetSales());
        BigDecimal grossMarginPct = UnitNormalizationUtil.safeDividePct(pnl.getGrossProfit(), pnl.getNetSales());

        Map<LocalDate, BigDecimal[]> dailyMap = new TreeMap<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            dailyMap.put(cursor, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            cursor = cursor.plusDays(1);
        }
        for (Order o : orders) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) continue;
            LocalDate d = o.getPlacedAt().atZone(zone).toLocalDate();
            if (dailyMap.containsKey(d)) {
                BigDecimal[] vals = dailyMap.get(d);
                vals[0] = vals[0].add(o.getSubtotal().subtract(o.getDiscountAmount()));
                vals[1] = vals[1].add(o.getSubtotal().subtract(o.getDiscountAmount()).subtract(o.getCogsAmount()));
            }
        }

        List<AnalyticsDtos.DailyTrendPoint> trend = dailyMap.entrySet().stream()
                .map(e -> AnalyticsDtos.DailyTrendPoint.builder()
                        .date(e.getKey())
                        .grossSales(e.getValue()[0].setScale(2, RoundingMode.HALF_UP))
                        .netSales(e.getValue()[0].setScale(2, RoundingMode.HALF_UP))
                        .netProfit(e.getValue()[1].setScale(2, RoundingMode.HALF_UP))
                        .orderCount(0)
                        .volumeKg(BigDecimal.ZERO)
                        .build())
                .toList();

        BigDecimal cashGap = onlineCaptured.subtract(pnl.getOperatingProfit()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discAndRet = (pnl.getSalesDiscounts() != null ? pnl.getSalesDiscounts() : BigDecimal.ZERO)
                .add(pnl.getCustomerReturnCredits() != null ? pnl.getCustomerReturnCredits() : BigDecimal.ZERO);

        return AnalyticsDtos.FinancialAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .grossSalesRevenue(pnl.getRecognizedGrossSales())
                .discountsAndReturns(discAndRet)
                .netRevenue(pnl.getNetSales())
                .cogsAmount(pnl.getCostOfGoodsSold())
                .grossProfit(pnl.getGrossProfit())
                .grossMarginPct(grossMarginPct)
                .operatingExpenses(pnl.getOperatingExpenses())
                .wastageLoss(pnl.getRecognizedWastageLoss())
                .netProfit(pnl.getOperatingProfit())
                .netMarginPct(netMarginPct)
                .gstCollected(gstCollected)
                .paymentCollectedTotal(onlineCaptured.setScale(2, RoundingMode.HALF_UP))
                .cashInflowVsProfitGap(cashGap)
                .totalSupplierPurchases(supplierPurchases)
                .outstandingReceivables(receivables != null ? receivables.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .outstandingPayables(payables != null ? payables.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .expenseByCategory(expByCat)
                .dailyFinancialTrend(trend)
                .gstDisclaimer("Informational internal analytics summary — not an audited statutory GSTR filing.")
                .build();
    }
}
