package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.AnalyticsDailyInventory;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryRiskLevel;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.repository.AnalyticsDailyInventoryRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryAnalyticsService {

    private final ProductRepository productRepository;
    private final InventoryBatchRepository batchRepository;
    private final AnalyticsDailyInventoryRepository dailyInventoryRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.InventoryAnalyticsDto getInventoryAnalytics() {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        List<Product> products = productRepository.findByProductStatus(ProductStatus.ACTIVE);

        int inStock = 0;
        int lowStock = 0;
        int oos = 0;
        for (Product p : products) {
            BigDecimal sellable = batchRepository.calculateSellableStock(p.getId(), today);
            if (sellable == null || sellable.compareTo(BigDecimal.ZERO) <= 0) {
                oos++;
            } else if (sellable.compareTo(p.getLowStockThreshold()) <= 0) {
                lowStock++;
                inStock++;
            } else {
                inStock++;
            }
        }

        List<InventoryBatch> batches = batchRepository.findAll();
        BigDecimal totalAvailKg = BigDecimal.ZERO;
        BigDecimal totalResKg = BigDecimal.ZERO;
        BigDecimal valuation = BigDecimal.ZERO;
        int exp3 = 0;
        int exp7 = 0;
        int expired = 0;
        List<AnalyticsDtos.InventoryBatchRiskSummaryDto> expiringList = new ArrayList<>();

        for (InventoryBatch b : batches) {
            if (b.getAvailableQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            Product p = b.getProduct();
            BigDecimal availKg = UnitNormalizationUtil.toKilograms(b.getAvailableQuantity(), b.getUnitOfMeasure(), p);
            BigDecimal resKg = UnitNormalizationUtil.toKilograms(b.getReservedQuantity(), b.getUnitOfMeasure(), p);
            BigDecimal unitCost = b.getLandedUnitCost() != null && b.getLandedUnitCost().compareTo(BigDecimal.ZERO) > 0
                    ? b.getLandedUnitCost()
                    : (b.getPurchasePrice() != null ? b.getPurchasePrice()
                    : (p != null && p.getBasePrice() != null ? p.getBasePrice() : BigDecimal.ZERO));
            BigDecimal val = b.getAvailableQuantity().multiply(unitCost).setScale(2, RoundingMode.HALF_UP);

            if (b.getBatchStatus() == BatchStatus.AVAILABLE || b.getBatchStatus() == BatchStatus.LOW_STOCK) {
                totalAvailKg = totalAvailKg.add(availKg);
                totalResKg = totalResKg.add(resKg);
                valuation = valuation.add(val);
            }

            if (b.getExpiryDate() != null) {
                long daysLeft = ChronoUnit.DAYS.between(today, b.getExpiryDate());
                if (daysLeft < 0) {
                    expired++;
                } else if (daysLeft <= 7) {
                    exp7++;
                    if (daysLeft <= 3) exp3++;
                    InventoryRiskLevel risk = daysLeft <= 1 ? InventoryRiskLevel.CRITICAL
                            : (daysLeft <= 3 ? InventoryRiskLevel.HIGH : InventoryRiskLevel.MEDIUM);
                    expiringList.add(AnalyticsDtos.InventoryBatchRiskSummaryDto.builder()
                            .batchId(b.getId())
                            .batchNumber(b.getBatchNumber())
                            .productId(p != null ? p.getId() : null)
                            .productName(p != null ? p.getName() : "Unknown")
                            .supplierName(p != null && p.getSupplier() != null ? p.getSupplier().getSupplierName() : "Internal")
                            .availableQtyKg(availKg)
                            .reservedQtyKg(resKg)
                            .expiryDate(b.getExpiryDate())
                            .daysToExpiry((int) daysLeft)
                            .estimatedValue(val)
                            .riskLevel(risk.name())
                            .build());
                }
            }
        }

        expiringList.sort(Comparator.comparingInt(AnalyticsDtos.InventoryBatchRiskSummaryDto::getDaysToExpiry));
        List<AnalyticsDailyInventory> history = dailyInventoryRepository
                .findByMetricDateBetweenOrderByMetricDateAsc(today.minusDays(29), today);
        List<AnalyticsDtos.DailyTrendPoint> stockTrend = history.stream()
                .map(h -> AnalyticsDtos.DailyTrendPoint.builder()
                        .date(h.getMetricDate())
                        .grossSales(h.getStockValuationAmount())
                        .netSales(h.getDailyWastageCost())
                        .netProfit(BigDecimal.ZERO)
                        .orderCount(h.getLowStockSkus())
                        .volumeKg(h.getTotalAvailableQtyKg())
                        .build())
                .toList();

        return AnalyticsDtos.InventoryAnalyticsDto.builder()
                .asOfDate(today)
                .totalSkus(products.size())
                .inStockSkus(inStock)
                .lowStockSkus(lowStock)
                .outOfStockSkus(oos)
                .expiringWithin3DaysCount(exp3)
                .expiringWithin7DaysCount(exp7)
                .expiredBatchesCount(expired)
                .totalAvailableQtyKg(totalAvailKg.setScale(3, RoundingMode.HALF_UP))
                .totalReservedQtyKg(totalResKg.setScale(3, RoundingMode.HALF_UP))
                .totalStockValuation(valuation.setScale(2, RoundingMode.HALF_UP))
                .weightedTurnoverRatio(history.isEmpty() ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                        : history.get(history.size() - 1).getTurnoverRatio())
                .expiringBatches(expiringList)
                .stockTrend(stockTrend)
                .build();
    }
}
