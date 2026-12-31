package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.config.AnalyticsProperties;
import com.freshbulk.entity.GoodsReceipt;
import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.entity.SupplierPerformanceScore;
import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.GoodsReceiptRepository;
import com.freshbulk.repository.PurchaseOrderRepository;
import com.freshbulk.repository.SupplierPerformanceScoreRepository;
import com.freshbulk.repository.SupplierProfileRepository;
import com.freshbulk.repository.WastageRecordRepository;
import com.freshbulk.service.BusinessSettingsService;
import com.freshbulk.service.SupplierPerformanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SupplierAnalyticsService {

    private final SupplierProfileRepository supplierRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final WastageRecordRepository wastageRecordRepository;
    private final SupplierPerformanceScoreRepository scorecardRepository;
    private final SupplierPerformanceService supplierPerformanceService;
    private final BusinessSettingsService settingsService;
    private final AnalyticsProperties analyticsProperties;

    /**
     * Weighted Supplier Scorecard:
     * - Quality Acceptance Rate: 35%
     * - On-Time Delivery Rate: 30%
     * - Price Competitiveness: 20%
     * - Order Fulfillment Rate: 15%
     */
    @Transactional
    public AnalyticsDtos.SupplierAnalyticsDto getSupplierAnalytics(LocalDate fromDate, LocalDate toDate, boolean persistScores) {
        LocalDate end = toDate != null ? toDate : LocalDate.now(settingsService.getConfiguredZone());
        LocalDate start = fromDate != null ? fromDate : end.minusDays(89);

        List<SupplierProfile> approvedSuppliers = supplierRepository.findAll().stream()
                .filter(s -> s.getVerificationStatus() == VerificationStatus.APPROVED)
                .toList();

        List<PurchaseOrder> allPeriodPos = purchaseOrderRepository.findByPurchaseDateBetweenOrderByPurchaseDateAsc(start, end);
        BigDecimal totalSpend = BigDecimal.ZERO;
        List<AnalyticsDtos.SupplierScorecardSummaryDto> cards = new ArrayList<>();

        int minObs = analyticsProperties.getMinSupplierObservations();
        BigDecimal onTimeSum = BigDecimal.ZERO;
        BigDecimal qualitySum = BigDecimal.ZERO;
        int scoredCount = 0;

        for (SupplierProfile sp : approvedSuppliers) {
            var perf = supplierPerformanceService.calculateSupplierPerformance(sp.getId());
            List<GoodsReceipt> grns = goodsReceiptRepository.findBySupplierIdOrderByReceivedDateDesc(sp.getId());
            int obsCount = grns.size();
            boolean hasEnough = obsCount >= minObs;

            BigDecimal wastageCost = wastageRecordRepository.sumEstimatedCostImpact(sp.getId(), start, end);
            if (wastageCost == null) wastageCost = BigDecimal.ZERO;

            BigDecimal rejectionPct = perf.getRejectionPercentage() != null ? perf.getRejectionPercentage() : BigDecimal.ZERO;
            BigDecimal qualityScore = BigDecimal.valueOf(100).subtract(rejectionPct).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            BigDecimal deliveryScore = perf.getOnTimeDeliveryPercentage() != null ? perf.getOnTimeDeliveryPercentage() : BigDecimal.ZERO;
            BigDecimal priceScore = perf.getAverageProcurementCost() != null && perf.getAverageProcurementCost().compareTo(BigDecimal.ZERO) > 0
                    ? new BigDecimal("85.00") : BigDecimal.ZERO;
            BigDecimal fulfillmentScore = perf.getTotalPurchaseOrders() > 0
                    ? BigDecimal.valueOf(perf.getCompletedPurchaseOrders() * 100.0 / perf.getTotalPurchaseOrders()).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            BigDecimal weighted = qualityScore.multiply(new BigDecimal("0.35"))
                    .add(deliveryScore.multiply(new BigDecimal("0.30")))
                    .add(priceScore.multiply(new BigDecimal("0.20")))
                    .add(fulfillmentScore.multiply(new BigDecimal("0.15")))
                    .setScale(2, RoundingMode.HALF_UP);

            String tier = !hasEnough ? "INSUFFICIENT_OBSERVATIONS"
                    : (weighted.compareTo(new BigDecimal("85")) >= 0 ? "GOLD"
                    : (weighted.compareTo(new BigDecimal("70")) >= 0 ? "SILVER" : "NEEDS_IMPROVEMENT"));

            BigDecimal suppSpend = perf.getTotalAcceptedPurchaseValue() != null ? perf.getTotalAcceptedPurchaseValue() : BigDecimal.ZERO;
            totalSpend = totalSpend.add(suppSpend);
            if (obsCount > 0) {
                onTimeSum = onTimeSum.add(deliveryScore);
                qualitySum = qualitySum.add(qualityScore);
                scoredCount++;
            }

            if (persistScores) {
                SupplierPerformanceScore entity = scorecardRepository
                        .findBySupplierIdAndPeriodStartAndPeriodEnd(sp.getId(), start, end)
                        .orElseGet(() -> SupplierPerformanceScore.builder()
                                .supplier(sp).periodStart(start).periodEnd(end).build());
                entity.setObservationCount(obsCount);
                entity.setQualityScore(qualityScore);
                entity.setDeliveryScore(deliveryScore);
                entity.setPriceCompetitivenessScore(priceScore);
                entity.setFulfillmentScore(fulfillmentScore);
                entity.setWeightedOverallScore(weighted);
                entity.setPerformanceTier(tier);
                entity.setHasSufficientObservations(hasEnough);
                entity.setComputedAt(Instant.now());
                scorecardRepository.save(entity);
            }

            cards.add(AnalyticsDtos.SupplierScorecardSummaryDto.builder()
                    .supplierId(sp.getId())
                    .supplierName(sp.getSupplierName())
                    .farmName(sp.getFarmName())
                    .observationCount(obsCount)
                    .hasSufficientObservations(hasEnough)
                    .totalSpend(suppSpend.setScale(2, RoundingMode.HALF_UP))
                    .acceptedQtyKg(perf.getTotalAcceptedQuantity() != null ? perf.getTotalAcceptedQuantity() : BigDecimal.ZERO)
                    .rejectedQtyKg(perf.getTotalRejectedQuantity() != null ? perf.getTotalRejectedQuantity() : BigDecimal.ZERO)
                    .qualityScore(qualityScore)
                    .deliveryScore(deliveryScore)
                    .priceScore(priceScore)
                    .fulfillmentScore(fulfillmentScore)
                    .weightedOverallScore(weighted)
                    .performanceTier(tier)
                    .wastageCostImpact(wastageCost.setScale(2, RoundingMode.HALF_UP))
                    .build());
        }

        cards.sort(Comparator.comparing(AnalyticsDtos.SupplierScorecardSummaryDto::getWeightedOverallScore).reversed());

        return AnalyticsDtos.SupplierAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .totalApprovedSuppliers(approvedSuppliers.size())
                .totalPurchaseOrders(allPeriodPos.size())
                .totalProcurementSpend(totalSpend.setScale(2, RoundingMode.HALF_UP))
                .avgOnTimeDeliveryPct(scoredCount > 0 ? onTimeSum.divide(BigDecimal.valueOf(scoredCount), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .avgQualityScore(scoredCount > 0 ? qualitySum.divide(BigDecimal.valueOf(scoredCount), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .scorecards(cards)
                .build();
    }
}
