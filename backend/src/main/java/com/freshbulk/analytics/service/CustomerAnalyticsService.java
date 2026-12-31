package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.CustomerLedgerEntry;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.CustomerSegment;
import com.freshbulk.entity.Order;
import com.freshbulk.enums.CustomerLedgerEntryType;
import com.freshbulk.enums.CustomerSegmentRfm;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.repository.CustomerLedgerEntryRepository;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.CustomerSegmentRepository;
import com.freshbulk.repository.OrderRepository;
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
public class CustomerAnalyticsService {

    private final CustomerProfileRepository customerProfileRepository;
    private final OrderRepository orderRepository;
    private final CustomerLedgerEntryRepository ledgerEntryRepository;
    private final CustomerSegmentRepository customerSegmentRepository;
    private final BusinessSettingsService settingsService;

    @Transactional
    public AnalyticsDtos.CustomerAnalyticsDto getCustomerAnalytics(boolean persistSegments) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate today = LocalDate.now(zone);
        Instant now = Instant.now();

        List<CustomerProfile> customers = customerProfileRepository.findAll();
        List<AnalyticsDtos.CustomerSegmentSummaryDto> summaries = new ArrayList<>();
        Map<String, Long> segmentCounts = new LinkedHashMap<>();
        for (CustomerSegmentRfm s : CustomerSegmentRfm.values()) {
            segmentCounts.put(s.name(), 0L);
        }

        BigDecimal bucket0_30 = BigDecimal.ZERO;
        BigDecimal bucket31_60 = BigDecimal.ZERO;
        BigDecimal bucket61_90 = BigDecimal.ZERO;
        BigDecimal bucket90Plus = BigDecimal.ZERO;
        BigDecimal totalReceivables = BigDecimal.ZERO;
        BigDecimal totalOverdue = BigDecimal.ZERO;
        int activeIn30Days = 0;
        int repeatCustomers = 0;
        int atRiskOrDormant = 0;

        for (CustomerProfile cp : customers) {
            Long userId = cp.getUser() != null ? cp.getUser().getId() : null;
            List<Order> orders = userId != null
                    ? orderRepository.findByCustomerId(userId).stream()
                        .filter(o -> o.getOrderStatus() != OrderStatus.CANCELLED && o.getOrderStatus() != OrderStatus.REJECTED)
                        .toList()
                    : List.of();

            int freq = orders.size();
            if (freq > 1) repeatCustomers++;

            BigDecimal monetary = orders.stream()
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal aov = freq > 0
                    ? monetary.divide(BigDecimal.valueOf(freq), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            Instant lastOrder = orders.stream()
                    .map(Order::getPlacedAt)
                    .filter(Objects::nonNull)
                    .max(Comparator.naturalOrder())
                    .orElse(null);

            int recencyDays = lastOrder != null
                    ? (int) Math.max(0, ChronoUnit.DAYS.between(lastOrder.atZone(zone).toLocalDate(), today))
                    : 999;

            if (recencyDays <= 30) activeIn30Days++;

            int rScore = scoreRecency(recencyDays);
            int fScore = scoreFrequency(freq);
            int mScore = scoreMonetary(monetary);
            CustomerSegmentRfm rfmSegment = classifyRfmSegment(freq, recencyDays, monetary, rScore, fScore, mScore);
            if (rfmSegment == CustomerSegmentRfm.AT_RISK_CUSTOMERS || rfmSegment == CustomerSegmentRfm.DORMANT_CUSTOMERS) {
                atRiskOrDormant++;
            }
            segmentCounts.merge(rfmSegment.name(), 1L, Long::sum);

            BigDecimal composite = BigDecimal.valueOf((rScore * 0.35 + fScore * 0.30 + mScore * 0.35) * 20.0)
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal outstanding = ledgerEntryRepository.calculateOutstandingBalance(cp.getId());
            if (outstanding == null) outstanding = BigDecimal.ZERO;
            outstanding = outstanding.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            totalReceivables = totalReceivables.add(outstanding);

            BigDecimal overdue = computeCustomerOverdue(cp.getId(), today, outstanding);
            totalOverdue = totalOverdue.add(overdue);

            BigDecimal[] aging = computeCustomerAgingBuckets(cp.getId(), today, outstanding);
            bucket0_30 = bucket0_30.add(aging[0]);
            bucket31_60 = bucket31_60.add(aging[1]);
            bucket61_90 = bucket61_90.add(aging[2]);
            bucket90Plus = bucket90Plus.add(aging[3]);

            BigDecimal creditLimit = cp.getCreditLimit() != null ? cp.getCreditLimit() : BigDecimal.ZERO;
            BigDecimal utilizationPct = UnitNormalizationUtil.safeDividePct(outstanding, creditLimit);

            if (persistSegments) {
                CustomerSegment seg = customerSegmentRepository.findByCustomerId(cp.getId())
                        .orElseGet(() -> CustomerSegment.builder().customer(cp).build());
                seg.setSegmentCode(rfmSegment);
                seg.setRecencyDays(recencyDays);
                seg.setFrequencyOrders(freq);
                seg.setMonetarySpend(monetary);
                seg.setRecencyScore(rScore);
                seg.setFrequencyScore(fScore);
                seg.setMonetaryScore(mScore);
                seg.setRfmCompositeScore(composite);
                seg.setComputedAt(now);
                customerSegmentRepository.save(seg);
            }

            summaries.add(AnalyticsDtos.CustomerSegmentSummaryDto.builder()
                    .customerId(cp.getId())
                    .businessName(cp.getBusinessName())
                    .businessType(cp.getBusinessType() != null ? cp.getBusinessType().name() : "OTHER")
                    .rfmSegment(rfmSegment.name())
                    .recencyDays(recencyDays)
                    .frequencyOrders(freq)
                    .monetarySpend(monetary)
                    .averageOrderValue(aov)
                    .rfmCompositeScore(composite)
                    .creditLimit(creditLimit.setScale(2, RoundingMode.HALF_UP))
                    .creditUsed(outstanding)
                    .creditUtilizationPct(utilizationPct)
                    .overdueBalance(overdue.setScale(2, RoundingMode.HALF_UP))
                    .build());
        }

        summaries.sort(Comparator.comparing(AnalyticsDtos.CustomerSegmentSummaryDto::getMonetarySpend).reversed());

        Map<String, BigDecimal> agingBuckets = new LinkedHashMap<>();
        agingBuckets.put("0-30 Days", bucket0_30.setScale(2, RoundingMode.HALF_UP));
        agingBuckets.put("31-60 Days", bucket31_60.setScale(2, RoundingMode.HALF_UP));
        agingBuckets.put("61-90 Days", bucket61_90.setScale(2, RoundingMode.HALF_UP));
        agingBuckets.put("90+ Days", bucket90Plus.setScale(2, RoundingMode.HALF_UP));

        return AnalyticsDtos.CustomerAnalyticsDto.builder()
                .asOfDate(today)
                .totalCustomers(customers.size())
                .activeCustomersInPeriod(activeIn30Days)
                .repeatCustomers(repeatCustomers)
                .atRiskOrDormantCustomers(atRiskOrDormant)
                .totalReceivables(totalReceivables.setScale(2, RoundingMode.HALF_UP))
                .totalOverdueReceivables(totalOverdue.setScale(2, RoundingMode.HALF_UP))
                .segmentCounts(segmentCounts)
                .creditAgingBuckets(agingBuckets)
                .topCustomers(summaries.stream().limit(10).toList())
                .customers(summaries)
                .build();
    }

    private BigDecimal computeCustomerOverdue(Long customerId, LocalDate today, BigDecimal outstanding) {
        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        BigDecimal dueDebits = ledgerEntryRepository.sumDueDebitsBeforeDate(customerId, today);
        if (dueDebits == null || dueDebits.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        return dueDebits.min(outstanding);
    }

    private BigDecimal[] computeCustomerAgingBuckets(Long customerId, LocalDate today, BigDecimal outstanding) {
        BigDecimal[] buckets = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) return buckets;
        List<CustomerLedgerEntry> entries = ledgerEntryRepository.findByCustomerIdOrderByTransactionDateAscIdAsc(customerId);
        BigDecimal remaining = outstanding;
        for (int i = entries.size() - 1; i >= 0 && remaining.compareTo(BigDecimal.ZERO) > 0; i--) {
            CustomerLedgerEntry e = entries.get(i);
            if (e.getDebitAmount() == null || e.getDebitAmount().compareTo(BigDecimal.ZERO) <= 0) continue;
            if (e.getEntryType() != CustomerLedgerEntryType.CREDIT_SALE && e.getEntryType() != CustomerLedgerEntryType.OPENING_BALANCE) continue;
            BigDecimal slice = remaining.min(e.getDebitAmount());
            long age = ChronoUnit.DAYS.between(e.getTransactionDate(), today);
            if (age <= 30) buckets[0] = buckets[0].add(slice);
            else if (age <= 60) buckets[1] = buckets[1].add(slice);
            else if (age <= 90) buckets[2] = buckets[2].add(slice);
            else buckets[3] = buckets[3].add(slice);
            remaining = remaining.subtract(slice);
        }
        return buckets;
    }

    private int scoreRecency(int days) {
        if (days <= 7) return 5;
        if (days <= 14) return 4;
        if (days <= 30) return 3;
        if (days <= 60) return 2;
        return 1;
    }

    private int scoreFrequency(int orders) {
        if (orders >= 20) return 5;
        if (orders >= 10) return 4;
        if (orders >= 5) return 3;
        if (orders >= 2) return 2;
        return 1;
    }

    private int scoreMonetary(BigDecimal spend) {
        if (spend.compareTo(new BigDecimal("100000")) >= 0) return 5;
        if (spend.compareTo(new BigDecimal("50000")) >= 0) return 4;
        if (spend.compareTo(new BigDecimal("15000")) >= 0) return 3;
        if (spend.compareTo(new BigDecimal("3000")) >= 0) return 2;
        return 1;
    }

    private CustomerSegmentRfm classifyRfmSegment(int freq, int recencyDays, BigDecimal spend, int r, int f, int m) {
        if (freq == 0 || recencyDays > 90) return CustomerSegmentRfm.DORMANT_CUSTOMERS;
        if (recencyDays > 45 && freq >= 2) return CustomerSegmentRfm.AT_RISK_CUSTOMERS;
        if (r >= 4 && f >= 4 && m >= 4) return CustomerSegmentRfm.CHAMPIONS;
        if (f >= 3 && m >= 3) return CustomerSegmentRfm.LOYAL_BULK_BUYERS;
        if (r >= 4 && freq <= 3) return CustomerSegmentRfm.NEW_CUSTOMERS;
        return CustomerSegmentRfm.HIGH_GROWTH_BUYERS;
    }
}
