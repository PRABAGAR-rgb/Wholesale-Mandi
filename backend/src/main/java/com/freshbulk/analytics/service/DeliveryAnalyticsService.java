package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.CodCollection;
import com.freshbulk.entity.CodSettlement;
import com.freshbulk.entity.Delivery;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.enums.CodSettlementStatus;
import com.freshbulk.enums.DeliveryStatus;
import com.freshbulk.repository.*;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DeliveryAnalyticsService {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryPartnerProfileRepository partnerRepository;
    private final DeliveryOtpRepository otpRepository;
    private final CodCollectionRepository codCollectionRepository;
    private final CodSettlementRepository codSettlementRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.DeliveryAnalyticsDto getDeliveryAnalytics(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        Instant fromTs = start.atStartOfDay(zone).toInstant();
        Instant toTs = end.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);

        List<Delivery> deliveries = deliveryRepository.findAll().stream()
                .filter(d -> d.getCreatedAt() != null && !d.getCreatedAt().isBefore(fromTs) && !d.getCreatedAt().isAfter(toTs))
                .toList();

        int delivered = 0;
        int failed = 0;
        int inTransit = 0;
        int onTime = 0;
        int otpVerified = 0;
        long totalMinutes = 0;
        int timingSamples = 0;

        Map<Long, PartnerAcc> partnerMap = new HashMap<>();

        for (Delivery d : deliveries) {
            DeliveryPartnerProfile dp = d.getDeliveryPartner();
            Long pid = dp != null ? dp.getId() : 0L;
            String pname = dp != null && dp.getUser() != null ? dp.getUser().getFullName() : "Unassigned";
            String vtype = dp != null && dp.getVehicleType() != null ? dp.getVehicleType() : "-";

            PartnerAcc acc = partnerMap.computeIfAbsent(pid, k -> new PartnerAcc(pid, pname, vtype));
            if (d.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
                delivered++;
                acc.delivered++;
                if (d.getEstimatedDeliveryTime() == null || d.getDeliveredAt() == null
                        || !d.getDeliveredAt().isAfter(d.getEstimatedDeliveryTime())) {
                    onTime++;
                    acc.onTime++;
                }
                if (d.getPickedUpAt() != null && d.getDeliveredAt() != null) {
                    long mins = Math.max(1, Duration.between(d.getPickedUpAt(), d.getDeliveredAt()).toMinutes());
                    totalMinutes += mins;
                    timingSamples++;
                    acc.totalMins += mins;
                    acc.timeCount++;
                }
                boolean verified = otpRepository.findTopByDeliveryIdOrderByCreatedAtDesc(d.getId())
                        .map(otp -> otp.getConsumedAt() != null)
                        .orElse(false);
                if (verified) otpVerified++;
            } else if (d.getDeliveryStatus() == DeliveryStatus.FAILED || d.getDeliveryStatus() == DeliveryStatus.DELIVERY_FAILED) {
                failed++;
                acc.failed++;
            } else if (d.getDeliveryStatus() == DeliveryStatus.IN_TRANSIT || d.getDeliveryStatus() == DeliveryStatus.OUT_FOR_DELIVERY) {
                inTransit++;
            }
        }

        BigDecimal codCollected = codCollectionRepository.findAll().stream()
                .filter(c -> c.getCollectedAt() != null && !c.getCollectedAt().isBefore(fromTs) && !c.getCollectedAt().isAfter(toTs))
                .map(CodCollection::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal codSettled = codSettlementRepository.findAll().stream()
                .filter(s -> s.getStatus() == CodSettlementStatus.SETTLED || s.getStatus() == CodSettlementStatus.PARTIALLY_SETTLED)
                .map(CodSettlement::getSettledAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal pendingCod = codCollectionRepository.findUnsettledCollections(null).stream()
                .map(CodCollection::getCollectedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<AnalyticsDtos.DeliveryPartnerStatDto> partnerStats = partnerMap.values().stream()
                .filter(p -> p.id > 0)
                .map(p -> AnalyticsDtos.DeliveryPartnerStatDto.builder()
                        .partnerId(p.id)
                        .partnerName(p.name)
                        .vehicleType(p.vehicleType)
                        .deliveredCount(p.delivered)
                        .failedCount(p.failed)
                        .onTimeRatePct(p.delivered > 0
                                ? BigDecimal.valueOf(p.onTime * 100.0 / p.delivered).setScale(2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO)
                        .codPendingAmount(codCollectionRepository.sumUnsettledAmountByPartner(p.id))
                        .avgMinutes(p.timeCount > 0
                                ? BigDecimal.valueOf((double) p.totalMins / p.timeCount).setScale(2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO)
                        .build())
                .sorted(Comparator.comparingInt(AnalyticsDtos.DeliveryPartnerStatDto::getDeliveredCount).reversed())
                .toList();

        return AnalyticsDtos.DeliveryAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .totalDeliveries(deliveries.size())
                .deliveredCount(delivered)
                .failedCount(failed)
                .inTransitCount(inTransit)
                .onTimeRatePct(delivered > 0 ? BigDecimal.valueOf(onTime * 100.0 / delivered).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .otpVerificationRatePct(delivered > 0 ? BigDecimal.valueOf(otpVerified * 100.0 / delivered).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .avgDeliveryMinutes(timingSamples > 0 ? BigDecimal.valueOf((double) totalMinutes / timingSamples).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .totalCodCollected(codCollected)
                .totalCodSettled(codSettled)
                .pendingCodSettlement(pendingCod)
                .partnerStats(partnerStats)
                .build();
    }

    private static final class PartnerAcc {
        final Long id;
        final String name;
        final String vehicleType;
        int delivered;
        int failed;
        int onTime;
        long totalMins;
        int timeCount;

        PartnerAcc(Long id, String name, String vehicleType) {
            this.id = id;
            this.name = name;
            this.vehicleType = vehicleType;
        }
    }
}
