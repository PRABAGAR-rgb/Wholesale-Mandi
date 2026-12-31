package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.WastageRecord;
import com.freshbulk.enums.WastageApprovalStatus;
import com.freshbulk.repository.OrderRepository;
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
import java.util.*;

@Service
@RequiredArgsConstructor
public class WastageAnalyticsService {

    private final WastageRecordRepository wastageRecordRepository;
    private final OrderRepository orderRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.WastageAnalyticsDto getWastageAnalytics(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);

        List<WastageRecord> records = wastageRecordRepository.findAll().stream()
                .filter(w -> w.getApprovalStatus() == WastageApprovalStatus.APPROVED
                        && w.getWastageDate() != null
                        && !w.getWastageDate().isBefore(start)
                        && !w.getWastageDate().isAfter(end))
                .toList();

        BigDecimal totalQtyKg = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        Map<String, Acc> byReason = new HashMap<>();
        Map<String, Acc> byProduct = new HashMap<>();
        Map<String, Acc> bySupplier = new HashMap<>();
        Map<LocalDate, Acc> daily = new TreeMap<>();

        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            daily.put(cursor, new Acc(BigDecimal.ZERO, BigDecimal.ZERO, 0));
            cursor = cursor.plusDays(1);
        }

        for (WastageRecord w : records) {
            BigDecimal kg = UnitNormalizationUtil.toKilograms(w.getWastedQuantity(), w.getUnit(), w.getProduct());
            BigDecimal cost = w.getEstimatedCostImpact() != null ? w.getEstimatedCostImpact() : BigDecimal.ZERO;
            totalQtyKg = totalQtyKg.add(kg);
            totalCost = totalCost.add(cost);

            String reason = w.getReason() != null ? w.getReason().name() : "OTHER";
            String product = w.getProduct() != null ? w.getProduct().getName() : "Unknown";
            String supplier = w.getSupplier() != null ? w.getSupplier().getSupplierName() : "Internal";

            byReason.merge(reason, new Acc(kg, cost, 1), Acc::add);
            byProduct.merge(product, new Acc(kg, cost, 1), Acc::add);
            bySupplier.merge(supplier, new Acc(kg, cost, 1), Acc::add);
            if (daily.containsKey(w.getWastageDate())) {
                daily.put(w.getWastageDate(), daily.get(w.getWastageDate()).add(new Acc(kg, cost, 1)));
            }
        }

        Instant fromTs = start.atStartOfDay(zone).toInstant();
        Instant toTs = end.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);
        BigDecimal soldKg = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(fromTs, toTs).stream()
                .map(o -> o.getTotalWeightKg() != null ? o.getTotalWeightKg() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal movedKg = soldKg.add(totalQtyKg);
        BigDecimal wastagePct = UnitNormalizationUtil.safeDividePct(totalQtyKg, movedKg);

        return AnalyticsDtos.WastageAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .totalWastageQtyKg(totalQtyKg.setScale(3, RoundingMode.HALF_UP))
                .totalWastageCost(totalCost.setScale(2, RoundingMode.HALF_UP))
                .wastagePctOfStockMoved(wastagePct)
                .totalWastageRecords(records.size())
                .byReason(toBreakdown(byReason))
                .byProduct(toBreakdown(byProduct))
                .bySupplier(toBreakdown(bySupplier))
                .dailyWastageTrend(daily.entrySet().stream().map(e -> AnalyticsDtos.DailyTrendPoint.builder()
                        .date(e.getKey())
                        .grossSales(e.getValue().cost().setScale(2, RoundingMode.HALF_UP))
                        .netSales(BigDecimal.ZERO)
                        .netProfit(BigDecimal.ZERO)
                        .orderCount(e.getValue().cnt())
                        .volumeKg(e.getValue().kg().setScale(3, RoundingMode.HALF_UP))
                        .build()).toList())
                .build();
    }

    private List<AnalyticsDtos.WastageBreakdownPoint> toBreakdown(Map<String, Acc> map) {
        return map.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Acc>, BigDecimal>comparing(e -> e.getValue().cost()).reversed())
                .map(e -> AnalyticsDtos.WastageBreakdownPoint.builder()
                        .key(e.getKey())
                        .qtyKg(e.getValue().kg().setScale(3, RoundingMode.HALF_UP))
                        .costImpact(e.getValue().cost().setScale(2, RoundingMode.HALF_UP))
                        .incidentCount(e.getValue().cnt())
                        .build())
                .toList();
    }

    private record Acc(BigDecimal kg, BigDecimal cost, int cnt) {
        Acc add(Acc other) {
            return new Acc(this.kg.add(other.kg), this.cost.add(other.cost), this.cnt + other.cnt);
        }
    }
}
