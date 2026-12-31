package com.freshbulk.service;

import com.freshbulk.config.PaymentProperties;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.PaymentPhase8Dtos;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.PaymentReconciliationRecord;
import com.freshbulk.entity.Refund;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ReconciliationStatus;
import com.freshbulk.enums.RefundStatus;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.InvoiceRepository;
import com.freshbulk.repository.PaymentReconciliationRecordRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.RefundRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Automated and manual payment reconciliation comparing FreshBulk database records
 * against Razorpay provider status and flagging mismatches, delayed captures, or missing records.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentReconciliationService {

    private final PaymentProperties paymentProperties;
    private final RazorpayGatewayService razorpayGatewayService;
    private final RazorpayPaymentService razorpayPaymentService;
    private final PaymentRepository paymentRepository;
    private final PaymentReconciliationRecordRepository reconciliationRepository;
    private final RefundRepository refundRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final ErpAuditService erpAuditService;

    @Scheduled(cron = "${app.payment.reconciliation-cron:0 */30 * * * *}")
    @Transactional
    public void scheduledReconciliation() {
        if (!paymentProperties.isGatewayEnabled()) {
            return;
        }
        Instant cutoff = Instant.now().minus(5, ChronoUnit.MINUTES);
        List<Payment> candidates = paymentRepository.findPendingGatewayPaymentsForReconciliation(
                List.of(PaymentStatus.CREATED, PaymentStatus.AUTHORIZED, PaymentStatus.PENDING),
                cutoff
        );
        for (Payment candidate : candidates) {
            try {
                reconcilePayment(candidate.getId(), null, null);
            } catch (Exception ex) {
                log.warn("Reconciliation check failed for payment {}: {}", candidate.getId(), ex.getMessage());
            }
        }
    }

    @Transactional
    public PaymentPhase8Dtos.ReconciliationRecordDto reconcilePayment(
            Long paymentId,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        PaymentReconciliationRecord rec = new PaymentReconciliationRecord();
        rec.setPayment(payment);
        rec.setOrder(payment.getOrder());
        rec.setInternalAmount(payment.getExpectedAmount() != null ? payment.getExpectedAmount() : payment.getAmount());
        rec.setInternalStatus(payment.getPaymentStatus());
        rec.setReconciledBy(actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null);
        rec.setReconciledAt(Instant.now());

        if (!"RAZORPAY".equalsIgnoreCase(payment.getPaymentProvider()) || !StringUtils.hasText(payment.getProviderOrderId())) {
            rec.setReconciliationStatus(ReconciliationStatus.RESOLVED);
            rec.setNotes("Offline or non-gateway payment record.");
            return toDto(reconciliationRepository.save(rec));
        }

        try {
            RazorpayGatewayService.GatewayOrderResult gwOrder = razorpayGatewayService.fetchOrder(payment.getProviderOrderId());
            BigDecimal gwOrderInr = paiseToInr(gwOrder.amountInPaise());
            rec.setProviderOrderAmount(gwOrderInr);
            rec.setProviderStatus(gwOrder.status());

            if (StringUtils.hasText(payment.getProviderPaymentId())) {
                RazorpayGatewayService.GatewayPaymentDetails gwPay = razorpayGatewayService.fetchPayment(payment.getProviderPaymentId());
                BigDecimal gwPayInr = paiseToInr(gwPay.amountInPaise());
                rec.setProviderStatus(gwPay.status());
                rec.setProviderAuthorizedAmount(gwPayInr);
                rec.setProviderCapturedAmount(gwPay.captured() ? gwPayInr : BigDecimal.ZERO);

                if (gwPay.captured() && payment.getPaymentStatus() != PaymentStatus.CAPTURED && payment.getPaymentStatus() != PaymentStatus.PAID) {
                    razorpayPaymentService.markPaymentCaptured(
                            payment,
                            gwPay.providerPaymentId(),
                            gwPay.amountInPaise(),
                            gwPay.feeInPaise(),
                            true,
                            false,
                            actorUserId,
                            "SYSTEM_RECON",
                            httpRequest
                    );
                    rec.setIssueType("DELAYED_CAPTURE_SYNCED");
                    rec.setReconciliationStatus(ReconciliationStatus.MATCHED);
                    rec.setNotes("Provider payment was captured; internal state synchronized automatically.");
                } else if (gwPayInr.compareTo(rec.getInternalAmount()) != 0) {
                    rec.setIssueType("AMOUNT_MISMATCH");
                    rec.setReconciliationStatus(ReconciliationStatus.MISMATCH);
                    rec.setNotes("Internal amount INR " + rec.getInternalAmount() + " != provider INR " + gwPayInr);
                } else {
                    rec.setReconciliationStatus(ReconciliationStatus.MATCHED);
                    rec.setNotes("Gateway payment matched internal DB state.");
                }
            } else if ("paid".equalsIgnoreCase(gwOrder.status())) {
                rec.setIssueType("MISSING_PAYMENT_ID");
                rec.setReconciliationStatus(ReconciliationStatus.MISMATCH);
                rec.setNotes("Provider order status is paid, awaiting webhook/payment ID sync.");
            } else if (payment.getExpiresAt() != null && payment.getExpiresAt().isBefore(Instant.now())) {
                rec.setIssueType("EXPIRED_UNPAID");
                rec.setReconciliationStatus(ReconciliationStatus.MATCHED);
                rec.setNotes("Checkout attempt expired without capture.");
                if (payment.getPaymentStatus() == PaymentStatus.CREATED) {
                    payment.setPaymentStatus(PaymentStatus.EXPIRED);
                    paymentRepository.save(payment);
                }
            } else {
                rec.setReconciliationStatus(ReconciliationStatus.PENDING);
                rec.setNotes("Payment still awaiting gateway completion (" + gwOrder.status() + ").");
            }
        } catch (Exception ex) {
            rec.setIssueType("GATEWAY_FETCH_ERROR");
            rec.setReconciliationStatus(ReconciliationStatus.MISMATCH);
            rec.setNotes(ex.getMessage() != null && ex.getMessage().length() > 480
                    ? ex.getMessage().substring(0, 480) : ex.getMessage());
        }

        PaymentReconciliationRecord saved = reconciliationRepository.save(rec);
        erpAuditService.record(
                actorUserId,
                actorUserId != null ? "ADMIN" : "SYSTEM",
                "PAYMENT_RECONCILED",
                "PAYMENT",
                payment.getId(),
                null,
                Map.of("status", saved.getReconciliationStatus().name(), "issue", String.valueOf(saved.getIssueType())),
                saved.getNotes(),
                httpRequest
        );
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentPhase8Dtos.ReconciliationRecordDto> listLogs(int page, int size) {
        Page<PaymentReconciliationRecord> p = reconciliationRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size));
        return PagedResponse.from(p.map(this::toDto));
    }

    @Transactional(readOnly = true)
    public PaymentPhase8Dtos.PaymentDashboardSummaryDto getDashboardSummary() {
        Instant startOfDay = LocalDate.now(ZoneId.of("Asia/Kolkata")).atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant now = Instant.now();

        BigDecimal todaysOnline = paymentRepository.sumCapturedOnlineBetween(startOfDay, now);
        List<Payment> allPayments = paymentRepository.findAll();

        BigDecimal totalCaptured = allPayments.stream()
                .map(p -> p.getCapturedAmount() != null ? p.getCapturedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalRefunded = allPayments.stream()
                .map(p -> p.getRefundedAmount() != null ? p.getRefundedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalFees = allPayments.stream()
                .map(p -> p.getGatewayFee() != null ? p.getGatewayFee() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal todaysCod = allPayments.stream()
                .filter(p -> p.getPaymentMethod() == PaymentMethod.CASH_ON_DELIVERY
                        && (p.getPaymentStatus() == PaymentStatus.PAID || p.getPaymentStatus() == PaymentStatus.CAPTURED)
                        && p.getPaidAt() != null && !p.getPaidAt().isBefore(startOfDay))
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long pendingCount = allPayments.stream()
                .filter(p -> p.getPaymentStatus() == PaymentStatus.PENDING
                        || p.getPaymentStatus() == PaymentStatus.CREATED)
                .count();
        long failedCount = allPayments.stream()
                .filter(p -> p.getPaymentStatus() == PaymentStatus.FAILED)
                .count();

        long pendingRefunds = refundRepository.findByStatusOrderByCreatedAtDesc(RefundStatus.REQUESTED, PageRequest.of(0, 1)).getTotalElements();
        long reconIssues = reconciliationRepository.findAll().stream()
                .filter(r -> r.getReconciliationStatus() == ReconciliationStatus.MISMATCH)
                .count();

        return PaymentPhase8Dtos.PaymentDashboardSummaryDto.builder()
                .gatewayEnabled(paymentProperties.isGatewayEnabled())
                .gatewayMode(paymentProperties.getMode())
                .todaysOnlinePayments(todaysOnline != null ? todaysOnline : BigDecimal.ZERO)
                .todaysCodCollections(todaysCod)
                .pendingPaymentsCount(pendingCount)
                .failedPaymentsCount(failedCount)
                .totalCapturedAmount(totalCaptured)
                .totalRefundedAmount(totalRefunded)
                .pendingRefundsCount(pendingRefunds)
                .totalGatewayFees(totalFees)
                .generatedInvoicesCount(invoiceRepository.count())
                .reconciliationIssuesCount(reconIssues)
                .build();
    }

    private BigDecimal paiseToInr(long paise) {
        return BigDecimal.valueOf(paise).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private PaymentPhase8Dtos.ReconciliationRecordDto toDto(PaymentReconciliationRecord r) {
        return PaymentPhase8Dtos.ReconciliationRecordDto.builder()
                .id(r.getId())
                .paymentId(r.getPayment().getId())
                .paymentReference(r.getPayment().getPaymentReference())
                .orderId(r.getOrder().getId())
                .orderNumber(r.getOrder().getOrderNumber())
                .internalAmount(r.getInternalAmount())
                .providerOrderAmount(r.getProviderOrderAmount())
                .providerAuthorizedAmount(r.getProviderAuthorizedAmount())
                .providerCapturedAmount(r.getProviderCapturedAmount())
                .providerRefundedAmount(r.getProviderRefundedAmount())
                .internalStatus(r.getInternalStatus())
                .providerStatus(r.getProviderStatus())
                .issueType(r.getIssueType())
                .reconciliationStatus(r.getReconciliationStatus())
                .notes(r.getNotes())
                .reconciledAt(r.getReconciledAt())
                .build();
    }
}
