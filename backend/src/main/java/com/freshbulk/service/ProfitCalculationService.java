package com.freshbulk.service;

import com.freshbulk.dto.erp.BusinessReportDtos;
import com.freshbulk.entity.BusinessExpense;
import com.freshbulk.entity.CustomerReturn;
import com.freshbulk.entity.InventoryCostRecord;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.enums.CustomerReturnStatus;
import com.freshbulk.enums.ExpenseApprovalStatus;
import com.freshbulk.enums.InventoryCostRecordType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.repository.BusinessExpenseRepository;
import com.freshbulk.repository.CustomerLedgerEntryRepository;
import com.freshbulk.repository.CustomerReturnRepository;
import com.freshbulk.repository.InventoryCostRecordRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.SupplierLedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Management accounting engine implementing FreshBulk P&L formulas:
 * - Recognized Sales = DELIVERED orders (COD / CREDIT) in period
 * - Net Sales = Recognized Gross Sales - Customer Discounts - Completed Customer Return Credits
 * - COGS = Historical COGS consumption minus sellable return cost restorations
 * - Gross Profit = Net Sales - COGS
 * - Operating Profit = Gross Profit - Posted Operating Expenses - Approved Wastage & Return Losses
 */
@Service
@RequiredArgsConstructor
public class ProfitCalculationService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InventoryCostRecordRepository costRecordRepository;
    private final BusinessExpenseRepository expenseRepository;
    private final CustomerReturnRepository customerReturnRepository;
    private final CustomerLedgerEntryRepository customerLedgerRepository;
    private final SupplierLedgerEntryRepository supplierLedgerRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public BusinessReportDtos.ProfitLossReportDto calculateProfitAndLoss(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        Instant startInstant = start.atStartOfDay(zone).toInstant();
        Instant endInstant = end.plusDays(1).atStartOfDay(zone).minusNanos(1).toInstant();

        List<Order> placedOrders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(startInstant, endInstant);
        BigDecimal placedOrderValue = BigDecimal.ZERO;
        BigDecimal recognizedGrossSales = BigDecimal.ZERO;
        BigDecimal salesDiscounts = BigDecimal.ZERO;

        for (Order o : placedOrders) {
            if (o.getOrderStatus() != OrderStatus.CANCELLED
                    && o.getOrderStatus() != OrderStatus.REJECTED
                    && o.getOrderStatus() != OrderStatus.EXPIRED) {
                placedOrderValue = placedOrderValue.add(o.getTotalAmount());
            }
            if (o.getOrderStatus() == OrderStatus.DELIVERED) {
                recognizedGrossSales = recognizedGrossSales.add(o.getSubtotal().add(o.getTaxAmount()).add(o.getDeliveryCharge()));
                salesDiscounts = salesDiscounts.add(o.getDiscountAmount());
            }
        }

        // Completed customer return credits issued in period
        BigDecimal returnCredits = customerReturnRepository.findAll().stream()
                .filter(cr -> cr.getStatus() == CustomerReturnStatus.COMPLETED
                        && cr.getUpdatedAt() != null
                        && !cr.getUpdatedAt().isBefore(startInstant)
                        && !cr.getUpdatedAt().isAfter(endInstant))
                .map(CustomerReturn::getTotalRefundCredit)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal netSales = recognizedGrossSales.subtract(salesDiscounts).subtract(returnCredits)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal cogsConsumed = costRecordRepository.sumTotalCostByTypeBetween(
                InventoryCostRecordType.COGS_CONSUMPTION, startInstant, endInstant);
        BigDecimal returnRestoredCost = costRecordRepository.sumTotalCostByTypeBetween(
                InventoryCostRecordType.CUSTOMER_RETURN_RESTORE, startInstant, endInstant);
        BigDecimal cogs = nonNull(cogsConsumed).subtract(nonNull(returnRestoredCost)).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal grossProfit = netSales.subtract(cogs).setScale(2, RoundingMode.HALF_UP);
        BigDecimal grossMarginPct = netSales.compareTo(BigDecimal.ZERO) > 0
                ? grossProfit.multiply(BigDecimal.valueOf(100)).divide(netSales, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<ExpenseApprovalStatus> postedStatuses = List.of(ExpenseApprovalStatus.APPROVED, ExpenseApprovalStatus.RECORDED);
        List<BusinessExpense> postedExpenses = expenseRepository.findByApprovalStatusInAndExpenseDateBetween(postedStatuses, start, end);
        BigDecimal operatingExpenses = postedExpenses.stream()
                .map(BusinessExpense::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        Map<String, CategoryTotals> expByCat = new LinkedHashMap<>();
        for (BusinessExpense e : postedExpenses) {
            expByCat.computeIfAbsent(e.getCategory().getName(), k -> new CategoryTotals())
                    .add(e.getAmount());
        }
        List<BusinessReportDtos.CategoryBreakdownDto> expenseCategories = expByCat.entrySet().stream()
                .map(en -> BusinessReportDtos.CategoryBreakdownDto.builder()
                        .label(en.getKey())
                        .amount(en.getValue().amount.setScale(2, RoundingMode.HALF_UP))
                        .count(en.getValue().count)
                        .build())
                .toList();

        BigDecimal wastageLoss = costRecordRepository.sumTotalCostByTypeBetween(
                InventoryCostRecordType.WASTAGE_LOSS, startInstant, endInstant);
        BigDecimal returnLoss = costRecordRepository.sumTotalCostByTypeBetween(
                InventoryCostRecordType.CUSTOMER_RETURN_LOSS, startInstant, endInstant);
        BigDecimal recognizedWastageLoss = nonNull(wastageLoss).add(nonNull(returnLoss)).setScale(2, RoundingMode.HALF_UP);

        BigDecimal operatingProfit = grossProfit
                .subtract(operatingExpenses)
                .subtract(recognizedWastageLoss)
                .setScale(2, RoundingMode.HALF_UP);

        // Product profitability breakdown from delivered order items & COGS snapshots
        List<BusinessReportDtos.ProductProfitabilityDto> productProfits = computeProductProfitability(placedOrders, startInstant, endInstant);

        BigDecimal outstandingRec = nonNull(customerLedgerRepository.calculateTotalOutstandingReceivables());
        BigDecimal outstandingPay = nonNull(supplierLedgerRepository.calculateTotalOutstandingPayables());

        return BusinessReportDtos.ProfitLossReportDto.builder()
                .fromDate(start)
                .toDate(end)
                .revenueRecognitionPolicy("Management accounting report: revenue recognized on DELIVERED orders; pending COD orders are excluded from collected payments until confirmed.")
                .inventoryCostingPolicy("Historical FEFO batch landed unit cost recorded at Goods Receipt; procurement freight charges capitalized into batch cost are not double-counted in operating expenses.")
                .placedOrderValue(placedOrderValue.setScale(2, RoundingMode.HALF_UP))
                .recognizedGrossSales(recognizedGrossSales.setScale(2, RoundingMode.HALF_UP))
                .salesDiscounts(salesDiscounts.setScale(2, RoundingMode.HALF_UP))
                .customerReturnCredits(returnCredits)
                .netSales(netSales)
                .costOfGoodsSold(cogs)
                .grossProfit(grossProfit)
                .grossMarginPercent(grossMarginPct)
                .operatingExpenses(operatingExpenses)
                .recognizedWastageLoss(recognizedWastageLoss)
                .operatingProfit(operatingProfit)
                .collectedPayments(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .outstandingReceivables(outstandingRec.setScale(2, RoundingMode.HALF_UP))
                .outstandingSupplierPayables(outstandingPay.setScale(2, RoundingMode.HALF_UP))
                .expenseCategories(expenseCategories)
                .productProfitability(productProfits)
                .build();
    }

    private List<BusinessReportDtos.ProductProfitabilityDto> computeProductProfitability(
            List<Order> orders, Instant startInstant, Instant endInstant) {
        Map<Long, ProductMetric> map = new LinkedHashMap<>();
        for (Order o : orders) {
            if (o.getOrderStatus() != OrderStatus.DELIVERED) continue;
            for (OrderItem oi : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                ProductMetric pm = map.computeIfAbsent(oi.getProduct().getId(),
                        k -> new ProductMetric(oi.getProduct().getId(), oi.getProductNameSnapshot(), oi.getSkuSnapshot()));
                pm.soldQty = pm.soldQty.add(oi.getQuantity());
                pm.revenue = pm.revenue.add(oi.getTotalPrice());
            }
        }
        List<InventoryCostRecord> cogsRecs = costRecordRepository.findByRecordTypeAndRecordedAtBetween(
                InventoryCostRecordType.COGS_CONSUMPTION, startInstant, endInstant);
        for (InventoryCostRecord r : cogsRecs) {
            ProductMetric pm = map.get(r.getProduct().getId());
            if (pm != null) {
                pm.cogs = pm.cogs.add(r.getTotalCost());
            }
        }
        List<BusinessReportDtos.ProductProfitabilityDto> result = new ArrayList<>();
        for (ProductMetric pm : map.values()) {
            BigDecimal gp = pm.revenue.subtract(pm.cogs).setScale(2, RoundingMode.HALF_UP);
            BigDecimal margin = pm.revenue.compareTo(BigDecimal.ZERO) > 0
                    ? gp.multiply(BigDecimal.valueOf(100)).divide(pm.revenue, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            result.add(BusinessReportDtos.ProductProfitabilityDto.builder()
                    .productId(pm.productId)
                    .productName(pm.productName)
                    .sku(pm.sku)
                    .soldQuantity(pm.soldQty.setScale(3, RoundingMode.HALF_UP))
                    .recognizedRevenue(pm.revenue.setScale(2, RoundingMode.HALF_UP))
                    .cogs(pm.cogs.setScale(2, RoundingMode.HALF_UP))
                    .grossProfit(gp)
                    .grossMarginPercent(margin)
                    .build());
        }
        result.sort((a, b) -> b.getGrossProfit().compareTo(a.getGrossProfit()));
        return result;
    }

    private BigDecimal nonNull(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static class CategoryTotals {
        BigDecimal amount = BigDecimal.ZERO;
        long count = 0;
        void add(BigDecimal a) {
            amount = amount.add(a);
            count++;
        }
    }

    private static class ProductMetric {
        final Long productId;
        final String productName;
        final String sku;
        BigDecimal soldQty = BigDecimal.ZERO;
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal cogs = BigDecimal.ZERO;

        ProductMetric(Long productId, String productName, String sku) {
            this.productId = productId;
            this.productName = productName;
            this.sku = sku;
        }
    }
}
