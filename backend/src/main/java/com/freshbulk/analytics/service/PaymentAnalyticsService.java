package com.freshbulk.analytics.service;

import com.freshbulk.analytics.dto.AnalyticsDtos;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.Refund;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.RefundStatus;
import com.freshbulk.repository.PaymentRepository;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PaymentAnalyticsService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final BusinessSettingsService settingsService;

    @Transactional(readOnly = true)
    public AnalyticsDtos.PaymentAnalyticsDto getPaymentAnalytics(LocalDate fromDate, LocalDate toDate) {
        ZoneId zone = settingsService.getConfiguredZone();
        LocalDate end = toDate != null ? toDate : LocalDate.now(zone);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        Instant fromTs = start.atStartOfDay(zone).toInstant();
        Instant toTs = end.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1);

        List<Payment> payments = paymentRepository.findAll().stream()
                .filter(p -> p.getCreatedAt() != null && !p.getCreatedAt().isBefore(fromTs) && !p.getCreatedAt().isAfter(toTs))
                .toList();

        int success = 0;
        int failed = 0;
        BigDecimal onlineAmt = BigDecimal.ZERO;
        BigDecimal codAmt = BigDecimal.ZERO;
        BigDecimal creditAmt = BigDecimal.ZERO;
        Map<String, Long> methodCounts = new LinkedHashMap<>();
        Map<String, BigDecimal> methodAmounts = new LinkedHashMap<>();
        Map<String, Long> failureReasons = new LinkedHashMap<>();

        for (Payment p : payments) {
            String methodKey = p.getPaymentMethod() != null ? p.getPaymentMethod().name() : "UNKNOWN";
            methodCounts.merge(methodKey, 1L, Long::sum);

            boolean isSuccess = p.getPaymentStatus() == PaymentStatus.CAPTURED
                    || p.getPaymentStatus() == PaymentStatus.PAID
                    || p.getPaymentStatus() == PaymentStatus.PARTIALLY_REFUNDED
                    || p.getPaymentStatus() == PaymentStatus.REFUNDED;

            if (isSuccess) {
                success++;
                BigDecimal val = p.getCapturedAmount().compareTo(BigDecimal.ZERO) > 0 ? p.getCapturedAmount() : p.getAmount();
                methodAmounts.merge(methodKey, val, BigDecimal::add);
                if (p.getPaymentMethod() == PaymentMethod.CASH_ON_DELIVERY || p.getPaymentMethod() == PaymentMethod.CASH) {
                    codAmt = codAmt.add(val);
                } else if (p.getPaymentMethod() == PaymentMethod.CREDIT || p.getPaymentMethod() == PaymentMethod.BUSINESS_CREDIT) {
                    creditAmt = creditAmt.add(val);
                } else {
                    onlineAmt = onlineAmt.add(val);
                }
            } else if (p.getPaymentStatus() == PaymentStatus.FAILED || p.getPaymentStatus() == PaymentStatus.EXPIRED) {
                failed++;
                String reason = p.getFailureReason() != null && !p.getFailureReason().isBlank()
                        ? p.getFailureReason() : p.getPaymentStatus().name();
                failureReasons.merge(reason, 1L, Long::sum);
            }
        }

        BigDecimal refundsProcessed = refundRepository.findAll().stream()
                .filter(r -> r.getStatus() == RefundStatus.PROCESSED && r.getProcessedAt() != null
                        && !r.getProcessedAt().isBefore(fromTs) && !r.getProcessedAt().isAfter(toTs))
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal successRate = payments.isEmpty() ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(success * 100.0 / payments.size()).setScale(2, RoundingMode.HALF_UP);

        return AnalyticsDtos.PaymentAnalyticsDto.builder()
                .fromDate(start)
                .toDate(end)
                .totalPaymentAttempts(payments.size())
                .successfulPayments(success)
                .failedPayments(failed)
                .successRatePct(successRate)
                .onlineCollectedAmount(onlineAmt.setScale(2, RoundingMode.HALF_UP))
                .codCollectedAmount(codAmt.setScale(2, RoundingMode.HALF_UP))
                .creditCollectedAmount(creditAmt.setScale(2, RoundingMode.HALF_UP))
                .totalRefundsProcessed(refundsProcessed)
                .methodCounts(methodCounts)
                .methodAmounts(methodAmounts)
                .failureReasons(failureReasons)
                .build();
    }
}
