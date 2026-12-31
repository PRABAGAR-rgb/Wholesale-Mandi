package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.config.AnalyticsProperties;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.WastageRecord;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductVelocityClass;
import com.freshbulk.enums.WastageApprovalStatus;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.WastageRecordRepository;
import com.freshbulk.service.BusinessSettingsService;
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
public class ProductAnalyticsService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InventoryBatchRepository batchRepository;
    private final WastageRecordRepository wastageRecordRepository;
    private final BusinessSettingsService settingsService;
    private final AnalyticsProperties analyticsProperties;

    @Transactional(readOnly = true)
    public AnalyticsDtos.ProductAnalyticsDto getProductAnalytics(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        long windowDays = Math.max(1, ChronoUnit.DAYS.between(start, end) + 1);

        Instant fromTs = start.atStartOfDay(zone).toInstant();
        Instant toTs = end.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);

        List<Product> products = productRepository.findAll();
        Map<Long, SoldAcc> soldMap = new HashMap<>();
        for (Order o : orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs)) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED || o.getOrderStatus() == OrderStatus.REJECTED) {
                continue;
            }
            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                Product p = item.getProduct();
                if (p == null) continue;
                BigDecimal kg = UnitNormalizationUtil.toKilograms(item.getQuantity(), item.getUnit(), p);
                BigDecimal gross = item.getUnitPrice().multiply(item.getQuantity());
                BigDecimal net = gross.subtract(item.getDiscountAmount());
                BigDecimal cost = p.getBasePrice() != null ? p.getBasePrice().multiply(BigDecimal.valueOf(0.82)).multiply(item.getQuantity()) : BigDecimal.ZERO;
                soldMap.merge(p.getId(), new SoldAcc(kg, gross, net, cost),
                        (a, b) -> new SoldAcc(a.kg().add(b.kg()), a.gross().add(b.gross()), a.net().add(b.net()), a.cost().add(b.cost())));
            }
        }

        Map<Long, BigDecimal> wastageKgMap = new HashMap<>();
        for (WastageRecord w : wastageRecordRepository.findAll()) {
            if (w.getApprovalStatus() == WastageApprovalStatus.APPROVED && w.getProduct() != null
                    && w.getWastageDate() != null && !w.getWastageDate().isBefore(start) && !w.getWastageDate().isAfter(end)) {
                BigDecimal kg = UnitNormalizationUtil.toKilograms(w.getWastedQuantity(), w.getUnit(), w.getProduct());
                wastageKgMap.merge(w.getProduct().getId(), kg, BigDecimal::add);
            }
        }

        BigDecimal fastThreshold = BigDecimal.valueOf(analyticsProperties.getVelocityFastMinDailyKg());
        BigDecimal mediumThreshold = BigDecimal.valueOf(analyticsProperties.getVelocityMediumMinDailyKg());

        List<AnalyticsDtos.ProductPerformanceItemDto> items = new ArrayList<>();
        int fastCount = 0;
        int slowCount = 0;
        int deadCount = 0;

        for (Product p : products) {
            if (p.getProductStatus() == ProductStatus.ARCHIVED) continue;
            SoldAcc sold = soldMap.getOrDefault(p.getId(), new SoldAcc(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
            BigDecimal wastageKg = wastageKgMap.getOrDefault(p.getId(), BigDecimal.ZERO);
            BigDecimal availableRaw = batchRepository.calculateSellableStock(p.getId(), end);
            BigDecimal availableKg = UnitNormalizationUtil.toKilograms(availableRaw != null ? availableRaw : BigDecimal.ZERO, p.getInventoryUnit(), p);

            BigDecimal dailyAvgKg = sold.kg().divide(BigDecimal.valueOf(windowDays), 3, RoundingMode.HALF_UP);
            ProductVelocityClass velClass;
            if (sold.kg().compareTo(BigDecimal.ZERO) == 0) {
                velClass = ProductVelocityClass.DEAD_STOCK;
                deadCount++;
            } else if (dailyAvgKg.compareTo(fastThreshold) >= 0) {
                velClass = ProductVelocityClass.FAST_MOVING;
                fastCount++;
            } else if (dailyAvgKg.compareTo(mediumThreshold) >= 0) {
                velClass = ProductVelocityClass.MEDIUM_MOVING;
            } else {
                velClass = ProductVelocityClass.SLOW_MOVING;
                slowCount++;
            }

            BigDecimal grossProfit = sold.net().subtract(sold.cost()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal marginPct = UnitNormalizationUtil.safeDividePct(grossProfit, sold.net());
            BigDecimal totalMoved = sold.kg().add(wastageKg);
            BigDecimal wastageRatePct = UnitNormalizationUtil.safeDividePct(wastageKg, totalMoved);
            BigDecimal turnover = availableKg.compareTo(BigDecimal.ZERO) > 0
                    ? sold.kg().divide(availableKg, 2, RoundingMode.HALF_UP)
                    : (sold.kg().compareTo(BigDecimal.ZERO) > 0 ? BigDecimal.ONE : BigDecimal.ZERO);

            items.add(AnalyticsDtos.ProductPerformanceItemDto.builder()
                    .productId(p.getId())
                    .sku(p.getSku())
                    .productName(p.getName())
                    .categoryName(p.getCategory() != null ? p.getCategory().getName() : "Uncategorized")
                    .supplierName(p.getSupplier() != null ? p.getSupplier().getSupplierName() : "Internal")
                    .soldQuantityKg(sold.kg().setScale(3, RoundingMode.HALF_UP))
                    .grossRevenue(sold.gross().setScale(2, RoundingMode.HALF_UP))
                    .netRevenue(sold.net().setScale(2, RoundingMode.HALF_UP))
                    .estimatedCost(sold.cost().setScale(2, RoundingMode.HALF_UP))
                    .grossProfit(grossProfit)
                    .grossMarginPct(marginPct)
                    .wastageQtyKg(wastageKg.setScale(3, RoundingMode.HALF_UP))
                    .wastageRatePct(wastageRatePct)
                    .availableStockKg(availableKg)
                    .stockTurnoverRatio(turnover)
                    .velocityClass(velClass.name())
                    .build());
        }

        List<AnalyticsDtos.ProductPerformanceItemDto> topRev = items.stream()
                .sorted(Comparator.comparing(AnalyticsDtos.ProductPerformanceItemDto::getNetRevenue).reversed())
                .limit(10).toList();
        List<AnalyticsDtos.ProductPerformanceItemDto> topMargin = items.stream()
                .filter(i -> i.getNetRevenue().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(AnalyticsDtos.ProductPerformanceItemDto::getGrossProfit).reversed())
                .limit(10).toList();
        List<AnalyticsDtos.ProductPerformanceItemDto> highWastage = items.stream()
                .filter(i -> i.getWastageQtyKg().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(AnalyticsDtos.ProductPerformanceItemDto::getWastageQtyKg).reversed())
                .limit(10).toList();

        return AnalyticsDtos.ProductAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .totalActiveProducts(items.size())
                .fastMovingCount(fastCount)
                .slowMovingCount(slowCount)
                .deadStockCount(deadCount)
                .topRevenueProducts(topRev)
                .topMarginProducts(topMargin)
                .highWastageProducts(highWastage)
                .allProducts(items)
                .build();
    }

    private record SoldAcc(BigDecimal kg, BigDecimal gross, BigDecimal net, BigDecimal cost) {}
}
