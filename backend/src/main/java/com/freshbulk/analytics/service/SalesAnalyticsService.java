package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.Refund;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.RefundStatus;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.RefundRepository;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SalesAnalyticsService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final RefundRepository refundRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.SalesAnalyticsDto getSalesAnalytics(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);

        Instant fromTs = start.atStartOfDay(zone).toInstant();
        Instant toTs = end.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);

        List<Order> orders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs);
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal qtyKg = BigDecimal.ZERO;
        int completed = 0;
        int cancelled = 0;

        Map<String, Integer> statusDist = new LinkedHashMap<>();
        Map<String, BigDecimal> paymentMethodRev = new LinkedHashMap<>();
        Map<Integer, Integer> hourlyDist = new TreeMap<>();
        Map<Long, Integer> customerOrderCounts = new HashMap<>();
        Map<LocalDate, BigDecimal> dayGross = new TreeMap<>();
        Map<LocalDate, BigDecimal> dayNet = new TreeMap<>();
        Map<LocalDate, Integer> dayCount = new TreeMap<>();
        Map<LocalDate, BigDecimal> dayKg = new TreeMap<>();
        Map<Long, CategoryAcc> catMap = new HashMap<>();

        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            dayGross.put(cursor, BigDecimal.ZERO);
            dayNet.put(cursor, BigDecimal.ZERO);
            dayCount.put(cursor, 0);
            dayKg.put(cursor, BigDecimal.ZERO);
            cursor = cursor.plusDays(1);
        }

        for (Order o : orders) {
            statusDist.merge(o.getOrderStatus().name(), 1, Integer::sum);
            int hour = o.getPlacedAt().atZone(zone).getHour();
            hourlyDist.merge(hour, 1, Integer::sum);

            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED || o.getOrderStatus() == OrderStatus.EXPIRED) {
                cancelled++;
                continue;
            }
            if (o.getOrderStatus() == OrderStatus.DELIVERED) {
                completed++;
            }
            gross = gross.add(o.getSubtotal());
            discount = discount.add(o.getDiscountAmount());
            net = net.add(o.getTotalAmount());
            tax = tax.add(o.getTaxAmount());
            qtyKg = qtyKg.add(o.getTotalWeightKg());
            if (o.getCustomer() != null) {
                customerOrderCounts.merge(o.getCustomer().getId(), 1, Integer::sum);
            }
            paymentMethodRev.merge(o.getPaymentMethod().name(), o.getTotalAmount(), BigDecimal::add);

            LocalDate d = o.getPlacedAt().atZone(zone).toLocalDate();
            if (dayGross.containsKey(d)) {
                dayGross.put(d, dayGross.get(d).add(o.getSubtotal()));
                dayNet.put(d, dayNet.get(d).add(o.getTotalAmount()));
                dayCount.put(d, dayCount.get(d) + 1);
                dayKg.put(d, dayKg.get(d).add(o.getTotalWeightKg()));
            }

            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                Product p = item.getProduct();
                Category c = p != null ? p.getCategory() : null;
                Long cid = c != null ? c.getId() : 0L;
                String cname = c != null ? c.getName() : "Uncategorized";
                BigDecimal lineNet = item.getUnitPrice().multiply(item.getQuantity()).subtract(item.getDiscountAmount());
                BigDecimal lineKg = UnitNormalizationUtil.toKilograms(item.getQuantity(), item.getUnit(), p);
                catMap.merge(cid, new CategoryAcc(cid, cname, lineNet, lineKg, 1),
                        (a, b) -> new CategoryAcc(a.id(), a.name(), a.rev().add(b.rev()), a.kg().add(b.kg()), a.cnt() + b.cnt()));
            }
        }

        BigDecimal refunds = refundRepository.findAll().stream()
                .filter(r -> r.getStatus() == RefundStatus.PROCESSED && r.getProcessedAt() != null
                        && !r.getProcessedAt().isBefore(fromTs) && !r.getProcessedAt().isAfter(toTs))
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        int activeOrders = orders.size() - cancelled;
        BigDecimal aov = activeOrders > 0
                ? net.divide(BigDecimal.valueOf(activeOrders), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        long repeatOrders = orders.stream()
                .filter(o -> o.getOrderStatus() != OrderStatus.CANCELLED && o.getCustomer() != null
                        && customerOrderCounts.getOrDefault(o.getCustomer().getId(), 0) > 1)
                .count();
        BigDecimal repeatPct = activeOrders > 0
                ? BigDecimal.valueOf(repeatOrders * 100.0 / activeOrders).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<AnalyticsDtos.DailyTrendPoint> trend = new ArrayList<>();
        for (LocalDate d : dayGross.keySet()) {
            trend.add(AnalyticsDtos.DailyTrendPoint.builder()
                    .date(d)
                    .grossSales(dayGross.get(d).setScale(2, RoundingMode.HALF_UP))
                    .netSales(dayNet.get(d).setScale(2, RoundingMode.HALF_UP))
                    .netProfit(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .orderCount(dayCount.get(d))
                    .volumeKg(dayKg.get(d).setScale(3, RoundingMode.HALF_UP))
                    .build());
        }

        final BigDecimal totalCatRev = catMap.values().stream().map(CategoryAcc::rev).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<AnalyticsDtos.CategoryBreakdownPoint> catPoints = catMap.values().stream()
                .sorted(Comparator.comparing(CategoryAcc::rev).reversed())
                .map(c -> AnalyticsDtos.CategoryBreakdownPoint.builder()
                        .categoryId(c.id())
                        .categoryName(c.name())
                        .revenue(c.rev().setScale(2, RoundingMode.HALF_UP))
                        .volumeKg(c.kg().setScale(3, RoundingMode.HALF_UP))
                        .orderCount(c.cnt())
                        .sharePct(UnitNormalizationUtil.safeDividePct(c.rev(), totalCatRev))
                        .build())
                .toList();

        return AnalyticsDtos.SalesAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .grossSales(gross.setScale(2, RoundingMode.HALF_UP))
                .discountTotal(discount.setScale(2, RoundingMode.HALF_UP))
                .refundTotal(refunds)
                .netSales(net.subtract(refunds).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP))
                .taxTotal(tax.setScale(2, RoundingMode.HALF_UP))
                .totalOrders(orders.size())
                .completedOrders(completed)
                .cancelledOrders(cancelled)
                .averageOrderValue(aov)
                .totalQuantityKg(qtyKg.setScale(3, RoundingMode.HALF_UP))
                .repeatCustomerOrderPct(repeatPct)
                .orderStatusDistribution(statusDist)
                .paymentMethodRevenue(paymentMethodRev)
                .hourlyOrderDistribution(hourlyDist)
                .dailyTrend(trend)
                .categorySales(catPoints)
                .build();
    }

    private record CategoryAcc(Long id, String name, BigDecimal rev, BigDecimal kg, int cnt) {}
}
