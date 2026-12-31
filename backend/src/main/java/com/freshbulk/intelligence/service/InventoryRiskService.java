package com.freshbulk.intelligence.service;

import com.freshbulk.analytics.service.UnitNormalizationUtil;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryRiskRecord;
import com.freshbulk.entity.Product;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.ForecastDataQuality;
import com.freshbulk.enums.InventoryRiskLevel;
import com.freshbulk.intelligence.dto.IntelligenceDtos;
import com.freshbulk.repository.DemandForecastRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryRiskRecordRepository;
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
public class InventoryRiskService {

    private final InventoryBatchRepository batchRepository;
    private final DemandForecastRepository forecastRepository;
    private final InventoryRiskRecordRepository riskRepository;
    private final BusinessSettingsService settingsService;

    @Transactional
    public List<IntelligenceDtos.InventoryRiskItemDto> assessBatchRisks() {
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        List<InventoryBatch> batches = batchRepository.findAll();
        List<IntelligenceDtos.InventoryRiskItemDto> list = new ArrayList<>();

        for (InventoryBatch b : batches) {
            if ((b.getBatchStatus() != BatchStatus.AVAILABLE && b.getBatchStatus() != BatchStatus.LOW_STOCK)
                    || b.getAvailableQuantity().compareTo(BigDecimal.ZERO) <= 0
                    || b.getExpiryDate() == null) {
                continue;
            }
            Product p = b.getProduct();
            long daysLeft = ChronoUnit.DAYS.between(today, b.getExpiryDate());
            if (daysLeft > 10) continue;

            BigDecimal availKg = UnitNormalizationUtil.toKilograms(b.getAvailableQuantity(), b.getUnitOfMeasure(), p);
            BigDecimal dailySalesKg = forecastRepository
                    .findByProductIdAndTargetDateBetweenOrderByTargetDateAsc(p.getId(), today.plusDays(1), today.plusDays(7))
                    .stream()
                    .filter(f -> f.getDataQuality() != ForecastDataQuality.INSUFFICIENT_DATA)
                    .map(f -> f.getPredictedQuantityKg())
                    .findFirst()
                    .orElse(new BigDecimal("10.000"));

            BigDecimal expectedSellable = daysLeft > 0
                    ? dailySalesKg.multiply(BigDecimal.valueOf(daysLeft)).setScale(3, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
            BigDecimal atRiskKg = availKg.subtract(expectedSellable).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
            BigDecimal unitCost = b.getLandedUnitCost() != null && b.getLandedUnitCost().compareTo(BigDecimal.ZERO) > 0
                    ? b.getLandedUnitCost()
                    : (b.getPurchasePrice() != null ? b.getPurchasePrice()
                    : (p.getBasePrice() != null ? p.getBasePrice().multiply(new BigDecimal("0.82")) : BigDecimal.ZERO));
            BigDecimal atRiskValue = atRiskKg.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);

            InventoryRiskLevel riskLevel;
            String action;
            if (daysLeft <= 0) {
                riskLevel = InventoryRiskLevel.CRITICAL;
                action = "Expired or expiring today — quarantine, inspect quality, or write off wastage immediately.";
            } else if (daysLeft <= 2 && atRiskKg.compareTo(BigDecimal.ZERO) > 0) {
                riskLevel = InventoryRiskLevel.CRITICAL;
                action = "Urgent clearance promotion (15-25% discount) for bulk buyers within 48h.";
            } else if (daysLeft <= 4 && atRiskKg.compareTo(BigDecimal.ZERO) > 0) {
                riskLevel = InventoryRiskLevel.HIGH;
                action = "Prioritize FEFO dispatch & offer bulk tier clearance.";
            } else if (atRiskKg.compareTo(BigDecimal.ZERO) > 0) {
                riskLevel = InventoryRiskLevel.MEDIUM;
                action = "Monitor daily sell-through rate vs remaining shelf life.";
            } else {
                riskLevel = InventoryRiskLevel.LOW;
                action = "Expected to clear naturally within shelf life.";
            }

            InventoryRiskRecord rec = riskRepository.findByInventoryBatchIdAndAssessmentDate(b.getId(), today)
                    .orElseGet(() -> InventoryRiskRecord.builder()
                            .inventoryBatch(b).product(p).assessmentDate(today).build());
            rec.setAvailableQtyKg(availKg);
            rec.setDaysRemainingToExpiry((int) daysLeft);
            rec.setForecastDailySalesKg(dailySalesKg);
            rec.setExpectedSellableQtyKg(expectedSellable);
            rec.setAtRiskQtyKg(atRiskKg);
            rec.setAtRiskValue(atRiskValue);
            rec.setRiskLevel(riskLevel);
            rec.setRecommendedAction(action);
            rec = riskRepository.save(rec);
            list.add(toDto(rec));
        }

        list.sort(Comparator.comparingInt(IntelligenceDtos.InventoryRiskItemDto::getDaysRemainingToExpiry));
        return list;
    }

    @Transactional(readOnly = true)
    public List<IntelligenceDtos.InventoryRiskItemDto> getLatestRisks() {
        List<InventoryRiskRecord> rows = riskRepository.findTop100ByOrderByAssessmentDateDescAtRiskValueDesc();
        return rows.stream().map(this::toDto).toList();
    }

    private IntelligenceDtos.InventoryRiskItemDto toDto(InventoryRiskRecord r) {
        return IntelligenceDtos.InventoryRiskItemDto.builder()
                .id(r.getId())
                .batchId(r.getInventoryBatch().getId())
                .batchNumber(r.getInventoryBatch().getBatchNumber())
                .productId(r.getProduct().getId())
                .productName(r.getProduct().getName())
                .assessmentDate(r.getAssessmentDate())
                .availableQtyKg(r.getAvailableQtyKg())
                .daysRemainingToExpiry(r.getDaysRemainingToExpiry())
                .forecastDailySalesKg(r.getForecastDailySalesKg())
                .expectedSellableQtyKg(r.getExpectedSellableQtyKg())
                .atRiskQtyKg(r.getAtRiskQtyKg())
                .atRiskValue(r.getAtRiskValue())
                .riskLevel(r.getRiskLevel().name())
                .recommendedAction(r.getRecommendedAction())
                .build();
    }
}
