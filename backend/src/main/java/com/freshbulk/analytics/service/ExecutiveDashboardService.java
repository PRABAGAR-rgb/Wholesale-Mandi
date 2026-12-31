package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.*;
import com.freshbulk.enums.*;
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
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ExecutiveDashboardService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final InventoryBatchRepository batchRepository;
    private final SupplierProfileRepository supplierRepository;
    private final SmartAlertRepository smartAlertRepository;
    private final DeliveryRepository deliveryRepository;
    private final CodCollectionRepository codCollectionRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ProfitCalculationService profitCalculationService;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.ExecutiveDashboardDto getExecutiveDashboard(
            String periodPreset,
            LocalDate customFrom,
            LocalDate customTo
    ) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);
        DateRange range = resolveRange(periodPreset, customFrom, customTo, today);
        long days = Math.max(1, ChronoUnit.DAYS.between(range.from(), range.to()) + 1);
        LocalDate prevTo = range.from().minusDays(1);
        LocalDate prevFrom = prevTo.minusDays(days - 1);

        Instant fromTs = range.from().atStartOfDay(zone).toInstant();
        Instant toTs = range.to().plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);
        Instant prevFromTs = prevFrom.atStartOfDay(zone).toInstant();
        Instant prevToTs = prevTo.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);

        List<Order> periodOrders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs);
        List<Order> prevOrders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(prevFromTs, prevToTs);

        OrderAggregate currAgg = aggregateOrders(periodOrders, zone);
        OrderAggregate prevAgg = aggregateOrders(prevOrders, zone);

        var pnl = profitCalculationService.calculateProfitAndLoss(range.from(), range.to());
        var prevPnl = profitCalculationService.calculateProfitAndLoss(prevFrom, prevTo);

        BigDecimal todayRevenue = sumDeliveredRevenueBetween(today.atStartOfDay(zone).toInstant(),
                today.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1));
        BigDecimal monthRevenue = sumDeliveredRevenueBetween(today.withDayOfMonth(1).atStartOfDay(zone).toInstant(),
                today.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1));
        BigDecimal yearRevenue = sumDeliveredRevenueBetween(today.withDayOfYear(1).atStartOfDay(zone).toInstant(),
                today.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1));

        BigDecimal paymentsCollected = sumCapturedPayments(fromTs, toTs);
        BigDecimal refundsIssued = sumRefunds(fromTs, toTs);

        InventorySnapshot inv = computeInventorySnapshot(today);
        DeliverySnapshot del = computeDeliverySnapshot(fromTs, toTs);

        int pendingSuppliers = (int) supplierRepository.countByVerificationStatus(VerificationStatus.PENDING);
        List<SmartAlert> openAlerts = smartAlertRepository.findByAlertStatusInOrderByCreatedAtDesc(
                List.of(AlertStatus.OPEN, AlertStatus.ACKNOWLEDGED));

        List<AnalyticsDtos.DailyTrendPoint> trend = buildDailyTrend(range.from(), range.to(), periodOrders, zone);
        List<AnalyticsDtos.CategoryBreakdownPoint> categories = buildCategoryBreakdown(periodOrders);

        return AnalyticsDtos.ExecutiveDashboardDto.builder()
                .periodPreset(range.preset())
                .fromDate(range.from())
                .toDate(range.to())
                .previousFromDate(prevFrom)
                .previousToDate(prevTo)
                .currency("INR")
                .timezone(zone.getId())
                .todayRevenue(todayRevenue)
                .monthRevenue(monthRevenue)
                .yearRevenue(yearRevenue)
                .grossSales(currAgg.grossSales())
                .netSales(currAgg.netSales())
                .grossProfit(pnl.getGrossProfit())
                .netProfit(pnl.getOperatingProfit())
                .totalExpenses(pnl.getOperatingExpenses())
                .totalWastageLoss(pnl.getRecognizedWastageLoss())
                .gstCollected(currAgg.gstCollected())
                .paymentCollected(paymentsCollected)
                .refundsIssued(refundsIssued)
                .revenueGrowth(buildGrowth(currAgg.netSales(), prevAgg.netSales(), range.comparisonLabel()))
                .orderGrowth(buildGrowth(BigDecimal.valueOf(currAgg.completedOrders()), BigDecimal.valueOf(prevAgg.completedOrders()), range.comparisonLabel()))
                .profitGrowth(buildGrowth(pnl.getOperatingProfit(), prevPnl.getOperatingProfit(), range.comparisonLabel()))
                .aovGrowth(buildGrowth(currAgg.aov(), prevAgg.aov(), range.comparisonLabel()))
                .totalOrders(currAgg.totalOrders())
                .completedOrders(currAgg.completedOrders())
                .cancelledOrders(currAgg.cancelledOrders())
                .pendingOrders(currAgg.pendingOrders())
                .averageOrderValue(currAgg.aov())
                .activeBuyingCustomers(currAgg.activeCustomerCount())
                .lowStockSkus(inv.lowStockSkus())
                .outOfStockSkus(inv.outOfStockSkus())
                .expiringSoonBatches(inv.expiringSoonBatches())
                .totalInventoryValuation(inv.valuation())
                .pendingSupplierApprovals(pendingSuppliers)
                .openSmartAlerts(openAlerts.size())
                .deliveryOnTimePct(del.onTimePct())
                .pendingCodSettlementAmount(del.pendingCodAmount())
                .salesAndProfitTrend(trend)
                .topCategories(categories)
                .urgentAlerts(openAlerts.stream().limit(6).map(a -> AnalyticsDtos.SmartAlertSummaryDto.builder()
                        .alertCode(a.getAlertCode())
                        .category(a.getCategory())
                        .severity(a.getSeverity().name())
                        .title(a.getTitle())
                        .description(a.getDescription())
                        .status(a.getAlertStatus().name())
                        .createdAt(a.getCreatedAt())
                        .build()).toList())
                .generatedAt(Instant.now())
                .build();
    }

    public static AnalyticsDtos.GrowthMetric buildGrowth(BigDecimal current, BigDecimal previous, String label) {
        BigDecimal curr = current != null ? current : BigDecimal.ZERO;
        BigDecimal prev = previous != null ? previous : BigDecimal.ZERO;
        BigDecimal diff = curr.subtract(prev).setScale(2, RoundingMode.HALF_UP);
        boolean noPrior = prev.compareTo(BigDecimal.ZERO) == 0;
        BigDecimal pct = noPrior
                ? (curr.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : new BigDecimal("100.00"))
                : diff.multiply(BigDecimal.valueOf(100)).divide(prev.abs(), 2, RoundingMode.HALF_UP);
        return AnalyticsDtos.GrowthMetric.builder()
                .currentValue(curr.setScale(2, RoundingMode.HALF_UP))
                .previousValue(prev.setScale(2, RoundingMode.HALF_UP))
                .absoluteChange(diff)
                .percentageChange(pct)
                .comparisonBasis(label)
                .noPriorBaseline(noPrior)
                .build();
    }

    public record DateRange(String preset, LocalDate from, LocalDate to, String comparisonLabel) {}

    public static DateRange resolveRange(String preset, LocalDate customFrom, LocalDate customTo, LocalDate today) {
        if (customFrom != null && customTo != null && !customFrom.isAfter(customTo)) {
            return new DateRange("CUSTOM", customFrom, customTo, "Previous equal period");
        }
        String normalized = preset == null ? "30D" : preset.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "TODAY" -> new DateRange("TODAY", today, today, "vs Yesterday");
            case "YESTERDAY" -> new DateRange("YESTERDAY", today.minusDays(1), today.minusDays(1), "vs Prior Day");
            case "7D" -> new DateRange("7D", today.minusDays(6), today, "vs Prior 7 Days");
            case "MONTH", "THIS_MONTH" -> new DateRange("MONTH", today.withDayOfMonth(1), today, "vs Prior Period");
            case "FY", "FINANCIAL_YEAR" -> {
                int fyStartYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
                yield new DateRange("FY", LocalDate.of(fyStartYear, 4, 1), today, "vs Prior FY Window");
            }
            case "YEAR", "THIS_YEAR" -> new DateRange("YEAR", today.withDayOfYear(1), today, "vs Prior Period");
            default -> new DateRange("30D", today.minusDays(29), today, "vs Prior 30 Days");
        };
    }

    private BigDecimal sumDeliveredRevenueBetween(Instant from, Instant to) {
        return orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(from, to).stream()
                .filter(o -> o.getOrderStatus() == OrderStatus.DELIVERED || o.getOrderStatus() == OrderStatus.CONFIRMED || o.getOrderStatus() == OrderStatus.DISPATCHED)
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal sumCapturedPayments(Instant from, Instant to) {
        BigDecimal online = paymentRepository.sumCapturedOnlineBetween(from, to);
        return online != null ? online.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal sumRefunds(Instant from, Instant to) {
        return refundRepository.findAll().stream()
                .filter(r -> r.getStatus() == RefundStatus.PROCESSED && r.getProcessedAt() != null
                        && !r.getProcessedAt().isBefore(from) && !r.getProcessedAt().isAfter(to))
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private OrderAggregate aggregateOrders(List<Order> orders, ZoneId zone) {
        int total = orders.size();
        int completed = 0;
        int cancelled = 0;
        int pending = 0;
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal discounts = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        BigDecimal gst = BigDecimal.ZERO;
        Set<Long> customers = new HashSet<>();

        for (Order o : orders) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED || o.getOrderStatus() == OrderStatus.EXPIRED) {
                cancelled++;
                continue;
            }
            if (o.getOrderStatus() == OrderStatus.DELIVERED) {
                completed++;
            } else {
                pending++;
            }
            gross = gross.add(o.getSubtotal());
            discounts = discounts.add(o.getDiscountAmount());
            net = net.add(o.getTotalAmount());
            gst = gst.add(o.getTaxAmount());
            if (o.getCustomer() != null) {
                customers.add(o.getCustomer().getId());
            }
        }
        int nonCancelled = total - cancelled;
        BigDecimal aov = nonCancelled > 0
                ? net.divide(BigDecimal.valueOf(nonCancelled), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new OrderAggregate(total, completed, cancelled, pending,
                gross.setScale(2, RoundingMode.HALF_UP),
                net.setScale(2, RoundingMode.HALF_UP),
                gst.setScale(2, RoundingMode.HALF_UP),
                aov, customers.size());
    }

    private InventorySnapshot computeInventorySnapshot(LocalDate today) {
        List<Product> active = productRepository.findByProductStatus(ProductStatus.ACTIVE);
        int low = 0;
        int oos = 0;
        for (Product p : active) {
            BigDecimal sellable = batchRepository.calculateSellableStock(p.getId(), today);
            if (sellable == null || sellable.compareTo(BigDecimal.ZERO) <= 0) {
                oos++;
            } else if (sellable.compareTo(p.getLowStockThreshold()) <= 0) {
                low++;
            }
        }
        List<InventoryBatch> batches = batchRepository.findAll();
        BigDecimal valuation = BigDecimal.ZERO;
        int expiringSoon = 0;
        for (InventoryBatch b : batches) {
            if (b.getBatchStatus() == BatchStatus.AVAILABLE && b.getAvailableQuantity().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal unitCost = b.getLandedUnitCost() != null && b.getLandedUnitCost().compareTo(BigDecimal.ZERO) > 0
                        ? b.getLandedUnitCost()
                        : (b.getPurchasePrice() != null ? b.getPurchasePrice()
                        : (b.getProduct() != null && b.getProduct().getBasePrice() != null ? b.getProduct().getBasePrice() : BigDecimal.ZERO));
                valuation = valuation.add(b.getAvailableQuantity().multiply(unitCost));
                if (b.getExpiryDate() != null && !b.getExpiryDate().isBefore(today) && !b.getExpiryDate().isAfter(today.plusDays(3))) {
                    expiringSoon++;
                }
            }
        }
        return new InventorySnapshot(low, oos, expiringSoon, valuation.setScale(2, RoundingMode.HALF_UP));
    }

    private DeliverySnapshot computeDeliverySnapshot(Instant fromTs, Instant toTs) {
        List<Delivery> deliveries = deliveryRepository.findAll().stream()
                .filter(d -> d.getCreatedAt() != null && !d.getCreatedAt().isBefore(fromTs) && !d.getCreatedAt().isAfter(toTs))
                .toList();
        int delivered = 0;
        int onTime = 0;
        for (Delivery d : deliveries) {
            if (d.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
                delivered++;
                if (d.getEstimatedDeliveryTime() == null || d.getDeliveredAt() == null
                        || !d.getDeliveredAt().isAfter(d.getEstimatedDeliveryTime())) {
                    onTime++;
                }
            }
        }
        BigDecimal onTimePct = delivered > 0
                ? BigDecimal.valueOf(onTime * 100.0 / delivered).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal unsettled = codCollectionRepository.findUnsettledCollections(null).stream()
                .map(CodCollection::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        return new DeliverySnapshot(onTimePct, unsettled);
    }

    private List<AnalyticsDtos.DailyTrendPoint> buildDailyTrend(LocalDate from, LocalDate to, List<Order> orders, ZoneId zone) {
        Map<LocalDate, BigDecimal> grossMap = new TreeMap<>();
        Map<LocalDate, BigDecimal> netMap = new TreeMap<>();
        Map<LocalDate, BigDecimal> profitMap = new TreeMap<>();
        Map<LocalDate, Integer> countMap = new TreeMap<>();
        Map<LocalDate, BigDecimal> weightMap = new TreeMap<>();

        LocalDate cursor = from;
        while (!cursor.isAfter(to)) {
            grossMap.put(cursor, BigDecimal.ZERO);
            netMap.put(cursor, BigDecimal.ZERO);
            profitMap.put(cursor, BigDecimal.ZERO);
            countMap.put(cursor, 0);
            weightMap.put(cursor, BigDecimal.ZERO);
            cursor = cursor.plusDays(1);
        }

        for (Order o : orders) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) {
                continue;
            }
            LocalDate d = o.getPlacedAt().atZone(zone).toLocalDate();
            if (grossMap.containsKey(d)) {
                grossMap.put(d, grossMap.get(d).add(o.getSubtotal()));
                netMap.put(d, netMap.get(d).add(o.getTotalAmount()));
                profitMap.put(d, profitMap.get(d).add(o.getSubtotal().subtract(o.getDiscountAmount()).subtract(o.getCogsAmount())));
                countMap.put(d, countMap.get(d) + 1);
                weightMap.put(d, weightMap.get(d).add(o.getTotalWeightKg()));
            }
        }

        List<AnalyticsDtos.DailyTrendPoint> list = new ArrayList<>();
        for (LocalDate d : grossMap.keySet()) {
            list.add(AnalyticsDtos.DailyTrendPoint.builder()
                    .date(d)
                    .grossSales(grossMap.get(d).setScale(2, RoundingMode.HALF_UP))
                    .netSales(netMap.get(d).setScale(2, RoundingMode.HALF_UP))
                    .netProfit(profitMap.get(d).setScale(2, RoundingMode.HALF_UP))
                    .orderCount(countMap.get(d))
                    .volumeKg(weightMap.get(d).setScale(3, RoundingMode.HALF_UP))
                    .build());
        }
        return list;
    }

    private List<AnalyticsDtos.CategoryBreakdownPoint> buildCategoryBreakdown(List<Order> orders) {
        Map<Long, CategoryAcc> map = new HashMap<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;

        for (Order o : orders) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) {
                continue;
            }
            List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(o.getId());
            for (OrderItem item : items) {
                Product prod = item.getProduct();
                Category cat = prod != null ? prod.getCategory() : null;
                Long catId = cat != null ? cat.getId() : 0L;
                String catName = cat != null ? cat.getName() : "Uncategorized";
                BigDecimal lineTotal = item.getUnitPrice().multiply(item.getQuantity()).subtract(item.getDiscountAmount());
                BigDecimal qtyKg = UnitNormalizationUtil.toKilograms(item.getQuantity(), item.getUnit(), prod);
                totalRevenue = totalRevenue.add(lineTotal);
                map.compute(catId, (k, v) -> v == null
                        ? new CategoryAcc(catId, catName, lineTotal, qtyKg, 1)
                        : new CategoryAcc(catId, catName, v.revenue().add(lineTotal), v.volumeKg().add(qtyKg), v.count() + 1));
            }
        }

        final BigDecimal denom = totalRevenue;
        return map.values().stream()
                .sorted(Comparator.comparing(CategoryAcc::revenue).reversed())
                .limit(10)
                .map(c -> AnalyticsDtos.CategoryBreakdownPoint.builder()
                        .categoryId(c.id())
                        .categoryName(c.name())
                        .revenue(c.revenue().setScale(2, RoundingMode.HALF_UP))
                        .volumeKg(c.volumeKg().setScale(3, RoundingMode.HALF_UP))
                        .orderCount(c.count())
                        .sharePct(UnitNormalizationUtil.safeDividePct(c.revenue(), denom))
                        .build())
                .toList();
    }

    private record OrderAggregate(int totalOrders, int completedOrders, int cancelledOrders, int pendingOrders,
                                  BigDecimal grossSales, BigDecimal netSales, BigDecimal gstCollected,
                                  BigDecimal aov, int activeCustomerCount) {}

    private record InventorySnapshot(int lowStockSkus, int outOfStockSkus, int expiringSoonBatches, BigDecimal valuation) {}

    private record DeliverySnapshot(BigDecimal onTimePct, BigDecimal pendingCodAmount) {}

    private record CategoryAcc(Long id, String name, BigDecimal revenue, BigDecimal volumeKg, int count) {}
}
