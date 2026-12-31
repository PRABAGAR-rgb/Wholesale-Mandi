package com.freshbulk.service;

import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.PaymentPhase8Dtos;
import com.freshbulk.entity.CustomerReturn;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.Refund;
import com.freshbulk.entity.RefundHistory;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.RefundStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.CustomerReturnRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.PaymentRepository;
import com.freshbulk.repository.RefundHistoryRepository;
import com.freshbulk.repository.RefundRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Full and partial refund workflow supporting Razorpay online refunds, manual/offline refund settlement,
 * cumulative cap validation, idempotent retries, credit note issuance, and financial audit logs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundRepository refundRepository;
    private final RefundHistoryRepository refundHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final CustomerReturnRepository customerReturnRepository;
    private final UserRepository userRepository;
    private final RazorpayGatewayService razorpayGatewayService;
    private final InvoiceService invoiceService;
    private final ErpNumberService erpNumberService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final ErpAuditService erpAuditService;

    @Transactional
    public PaymentPhase8Dtos.RefundDto requestRefund(
            PaymentPhase8Dtos.RequestRefundRequest req,
            Long requesterUserId,
            boolean isAdmin,
            HttpServletRequest httpRequest
    ) {
        if (StringUtils.hasText(req.getIdempotencyKey())) {
            Refund existing = refundRepository.findByIdempotencyKey(req.getIdempotencyKey().trim()).orElse(null);
            if (existing != null) {
                return toDto(existing);
            }
        }

        Order order = orderRepository.findById(req.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + req.getOrderId()));
        if (!isAdmin && !order.getCustomer().getId().equals(requesterUserId)) {
            throw new ForbiddenActionException("You are not authorized to request a refund for this order.");
        }

        Payment payment = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .filter(p -> p.getPaymentStatus() == PaymentStatus.CAPTURED
                        || p.getPaymentStatus() == PaymentStatus.PAID
                        || p.getPaymentStatus() == PaymentStatus.PARTIALLY_REFUNDED)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No captured or paid payment exists for order " + order.getOrderNumber() + "."));

        BigDecimal paidTotal = payment.getCapturedAmount().compareTo(BigDecimal.ZERO) > 0
                ? payment.getCapturedAmount() : payment.getAmount();
        BigDecimal alreadyReserved = refundRepository.sumRefundedAmountByPaymentAndStatuses(
                payment.getId(),
                List.of(RefundStatus.REQUESTED, RefundStatus.APPROVED, RefundStatus.PROCESSING, RefundStatus.PROCESSED)
        );
        BigDecimal remainingEligible = paidTotal.subtract(alreadyReserved).max(BigDecimal.ZERO);
        BigDecimal requestedAmount = req.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (requestedAmount.compareTo(remainingEligible) > 0) {
            throw new BadRequestException("Refund amount INR " + requestedAmount
                    + " exceeds remaining refundable balance INR " + remainingEligible + ".");
        }

        CustomerReturn linkedReturn = req.getCustomerReturnId() != null
                ? customerReturnRepository.findById(req.getCustomerReturnId()).orElse(null)
                : null;

        Refund refund = new Refund();
        refund.setRefundNumber(erpNumberService.nextNumber("RF"));
        refund.setOrder(order);
        refund.setPayment(payment);
        refund.setCustomerReturn(linkedReturn);
        refund.setCustomer(order.getCustomer());
        refund.setRefundType(requestedAmount.compareTo(paidTotal) == 0 ? "FULL" : "PARTIAL");
        refund.setAmount(requestedAmount);
        refund.setCurrency(payment.getCurrency());
        refund.setReason(req.getReason().trim());
        refund.setStatus(RefundStatus.REQUESTED);
        refund.setIdempotencyKey(StringUtils.hasText(req.getIdempotencyKey()) ? req.getIdempotencyKey().trim() : null);
        refund = refundRepository.save(refund);

        recordHistory(refund, null, RefundStatus.REQUESTED, requesterUserId, "Refund requested: " + refund.getReason());

        emailNotificationService.queueErpNotification(
                order.getCustomer(),
                EmailType.REFUND_REQUESTED,
                "RF-REQ-" + refund.getId(),
                "Arun Wholesale Mandi - Refund Request " + refund.getRefundNumber(),
                "Your refund request " + refund.getRefundNumber() + " for order " + order.getOrderNumber() + " has been submitted.",
                refund.getRefundNumber(),
                "REQUESTED",
                "Requested Amount: INR " + refund.getAmount() + " | Reason: " + refund.getReason(),
                "/customer/refunds"
        );
        notificationService.notifyAdmins(
                "New Refund Request " + refund.getRefundNumber(),
                order.getCustomer().getFullName() + " requested a refund of INR " + refund.getAmount() + " for order " + order.getOrderNumber(),
                NotificationType.PAYMENT_UPDATE,
                "REFUND",
                refund.getId()
        );
        erpAuditService.record(
                requesterUserId,
                isAdmin ? "ADMIN" : "CUSTOMER",
                "REFUND_REQUESTED",
                "REFUND",
                refund.getId(),
                null,
                Map.of("refundNumber", refund.getRefundNumber(), "amount", refund.getAmount()),
                refund.getReason(),
                httpRequest
        );
        return toDto(refund);
    }

    @Transactional
    public PaymentPhase8Dtos.RefundDto approveRefund(
            Long refundId,
            PaymentPhase8Dtos.RefundDecisionRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Refund refund = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund not found: " + refundId));
        if (refund.getStatus() != RefundStatus.REQUESTED) {
            throw new BadRequestException("Only REQUESTED refunds can be approved. Current status: " + refund.getStatus());
        }
        refund.setStatus(RefundStatus.APPROVED);
        refund.setApprovedBy(actorUserId);
        refund.setApprovedAt(Instant.now());
        refund = refundRepository.save(refund);

        recordHistory(refund, RefundStatus.REQUESTED, RefundStatus.APPROVED, actorUserId,
                req != null && StringUtils.hasText(req.getNotes()) ? req.getNotes() : "Approved for refund processing.");

        emailNotificationService.queueErpNotification(
                refund.getCustomer(),
                EmailType.REFUND_APPROVED,
                "RF-APP-" + refund.getId(),
                "Arun Wholesale Mandi - Refund Approved " + refund.getRefundNumber(),
                "Your refund request " + refund.getRefundNumber() + " (INR " + refund.getAmount() + ") has been approved.",
                refund.getRefundNumber(),
                "APPROVED",
                "Settlement processing will be initiated shortly.",
                "/customer/refunds"
        );
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "REFUND_APPROVED",
                "REFUND",
                refund.getId(),
                null,
                Map.of("refundNumber", refund.getRefundNumber(), "amount", refund.getAmount()),
                "Approved refund",
                httpRequest
        );
        return toDto(refund);
    }

    @Transactional
    public PaymentPhase8Dtos.RefundDto rejectRefund(
            Long refundId,
            PaymentPhase8Dtos.RefundDecisionRequest req,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Refund refund = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund not found: " + refundId));
        if (refund.getStatus() != RefundStatus.REQUESTED && refund.getStatus() != RefundStatus.APPROVED) {
            throw new BadRequestException("Cannot reject refund in status " + refund.getStatus());
        }
        String reason = req != null && StringUtils.hasText(req.getReason()) ? req.getReason().trim() : "Rejected by administrator.";
        RefundStatus prev = refund.getStatus();
        refund.setStatus(RefundStatus.REJECTED);
        refund.setRejectionReason(reason);
        refund = refundRepository.save(refund);

        recordHistory(refund, prev, RefundStatus.REJECTED, actorUserId, reason);
        notificationService.notifyUser(
                refund.getCustomer(),
                "Refund Rejected: " + refund.getRefundNumber(),
                "Refund request " + refund.getRefundNumber() + " was rejected: " + reason,
                NotificationType.PAYMENT_UPDATE,
                "REFUND",
                refund.getId()
        );
        erpAuditService.record(
                actorUserId,
                "ADMIN",
                "REFUND_REJECTED",
                "REFUND",
                refund.getId(),
                null,
                Map.of("refundNumber", refund.getRefundNumber(), "reason", reason),
                reason,
                httpRequest
        );
        return toDto(refund);
    }

    @Transactional
    public PaymentPhase8Dtos.RefundDto processRefund(
            Long refundId,
            Long actorUserId,
            HttpServletRequest httpRequest
    ) {
        Refund refund = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund not found: " + refundId));
        if (refund.getStatus() == RefundStatus.PROCESSED) {
            return toDto(refund);
        }
        if (refund.getStatus() != RefundStatus.APPROVED && refund.getStatus() != RefundStatus.FAILED) {
            throw new BadRequestException("Refund must be APPROVED before processing. Current status: " + refund.getStatus());
        }

        Payment payment = paymentRepository.findByIdForUpdate(refund.getPayment().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Linked payment not found"));
        RefundStatus prev = refund.getStatus();

        try {
            if ("RAZORPAY".equalsIgnoreCase(payment.getPaymentProvider())
                    && payment.getPaymentMethod() == PaymentMethod.RAZORPAY_ONLINE
                    && StringUtils.hasText(payment.getProviderPaymentId())) {
                RazorpayGatewayService.GatewayRefundResult res = razorpayGatewayService.createRefund(
                        payment.getProviderPaymentId(),
                        refund.getAmount(),
                        "FreshBulk refund " + refund.getRefundNumber()
                );
                refund.setProviderRefundId(res.providerRefundId());
                refund.setProviderStatus(res.status());
                refund.setStatus("processed".equalsIgnoreCase(res.status()) ? RefundStatus.PROCESSED : RefundStatus.PROCESSING);
            } else {
                refund.setProviderStatus("manual_processed");
                refund.setStatus(RefundStatus.PROCESSED);
            }

            refund.setProcessedBy(actorUserId);
            refund.setProcessedAt(Instant.now());
            refund.setFailureReason(null);
            refund = refundRepository.save(refund);

            if (refund.getStatus() == RefundStatus.PROCESSED) {
                finalizeProcessedRefundEffects(refund, payment, actorUserId);
            }
            recordHistory(refund, prev, refund.getStatus(), actorUserId, "Processed via gateway/settlement.");
            erpAuditService.record(
                    actorUserId,
                    "ADMIN",
                    "REFUND_PROCESSED",
                    "REFUND",
                    refund.getId(),
                    null,
                    Map.of("refundNumber", refund.getRefundNumber(), "status", refund.getStatus().name(), "providerRefundId", String.valueOf(refund.getProviderRefundId())),
                    "Executed refund disbursement",
                    httpRequest
            );
        } catch (Exception ex) {
            refund.setStatus(RefundStatus.FAILED);
            refund.setFailureReason(ex.getMessage() != null && ex.getMessage().length() > 480
                    ? ex.getMessage().substring(0, 480) : ex.getMessage());
            refund = refundRepository.save(refund);
            recordHistory(refund, prev, RefundStatus.FAILED, actorUserId, refund.getFailureReason());
            emailNotificationService.queueErpNotification(
                    refund.getCustomer(),
                    EmailType.REFUND_FAILED,
                    "RF-FAIL-" + refund.getId() + "-" + System.currentTimeMillis(),
                    "Arun Wholesale Mandi - Refund Processing Failed " + refund.getRefundNumber(),
                    "Refund " + refund.getRefundNumber() + " could not be processed automatically and requires manual review.",
                    refund.getRefundNumber(),
                    "FAILED",
                    refund.getFailureReason(),
                    "/customer/refunds"
            );
        }

        return toDto(refund);
    }

    @Transactional
    public void handleWebhookRefundUpdate(String providerRefundId, String providerStatus, boolean processed) {
        if (!StringUtils.hasText(providerRefundId)) {
            return;
        }
        refundRepository.findByProviderRefundId(providerRefundId).ifPresent(refund -> {
            RefundStatus prev = refund.getStatus();
            refund.setProviderStatus(providerStatus);
            if (processed && prev != RefundStatus.PROCESSED) {
                refund.setStatus(RefundStatus.PROCESSED);
                refund.setProcessedAt(Instant.now());
                Payment payment = paymentRepository.findByIdForUpdate(refund.getPayment().getId()).orElse(refund.getPayment());
                finalizeProcessedRefundEffects(refund, payment, null);
                recordHistory(refund, prev, RefundStatus.PROCESSED, null, "Confirmed via Razorpay refund webhook.");
            } else if (!processed && "failed".equalsIgnoreCase(providerStatus) && prev != RefundStatus.FAILED) {
                refund.setStatus(RefundStatus.FAILED);
                refund.setFailureReason("Gateway reported refund failure via webhook.");
                recordHistory(refund, prev, RefundStatus.FAILED, null, refund.getFailureReason());
            }
            refundRepository.save(refund);
        });
    }

    private void finalizeProcessedRefundEffects(Refund refund, Payment payment, Long actorUserId) {
        BigDecimal totalPaid = payment.getCapturedAmount().compareTo(BigDecimal.ZERO) > 0
                ? payment.getCapturedAmount() : payment.getAmount();
        BigDecimal newRefunded = payment.getRefundedAmount().add(refund.getAmount()).min(totalPaid);
        payment.setRefundedAmount(newRefunded);
        if (newRefunded.compareTo(totalPaid) >= 0) {
            payment.setPaymentStatus(PaymentStatus.REFUNDED);
        } else {
            payment.setPaymentStatus(PaymentStatus.PARTIALLY_REFUNDED);
        }
        paymentRepository.save(payment);

        Order order = refund.getOrder();
        order.setPaymentStatus(payment.getPaymentStatus());
        orderRepository.save(order);

        // Issue official GST Credit Note automatically for processed refund
        invoiceService.issueCreditNoteForRefund(refund, actorUserId);

        emailNotificationService.queueErpNotification(
                refund.getCustomer(),
                EmailType.REFUND_PROCESSED,
                "RF-OK-" + refund.getId(),
                "Arun Wholesale Mandi - Refund Completed " + refund.getRefundNumber(),
                "Your refund of INR " + refund.getAmount() + " for order " + order.getOrderNumber() + " has been processed.",
                refund.getRefundNumber(),
                "PROCESSED",
                "Reference: " + (refund.getProviderRefundId() != null ? refund.getProviderRefundId() : refund.getRefundNumber()),
                "/customer/refunds"
        );
        notificationService.notifyUser(
                refund.getCustomer(),
                "Refund Processed: " + refund.getRefundNumber(),
                "INR " + refund.getAmount() + " refunded for order " + order.getOrderNumber() + ".",
                NotificationType.PAYMENT_UPDATE,
                "REFUND",
                refund.getId()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentPhase8Dtos.RefundDto> getCustomerRefunds(Long customerId, int page, int size) {
        Page<Refund> p = refundRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, PageRequest.of(page, size));
        return PagedResponse.from(p.map(this::toDto));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentPhase8Dtos.RefundDto> getAdminRefunds(RefundStatus status, int page, int size) {
        Page<Refund> p = status != null
                ? refundRepository.findByStatusOrderByCreatedAtDesc(status, PageRequest.of(page, size))
                : refundRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size));
        return PagedResponse.from(p.map(this::toDto));
    }

    private void recordHistory(Refund r, RefundStatus prev, RefundStatus next, Long actorId, String notes) {
        RefundHistory h = new RefundHistory();
        h.setRefund(r);
        h.setPreviousStatus(prev);
        h.setNewStatus(next);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        h.setChangedBy(actor);
        h.setNotes(notes != null && notes.length() > 490 ? notes.substring(0, 490) : notes);
        refundHistoryRepository.save(h);
    }

    private PaymentPhase8Dtos.RefundDto toDto(Refund r) {
        return PaymentPhase8Dtos.RefundDto.builder()
                .id(r.getId())
                .refundNumber(r.getRefundNumber())
                .orderId(r.getOrder().getId())
                .orderNumber(r.getOrder().getOrderNumber())
                .paymentId(r.getPayment().getId())
                .customerReturnId(r.getCustomerReturn() != null ? r.getCustomerReturn().getId() : null)
                .customerId(r.getCustomer().getId())
                .customerName(r.getCustomer().getFullName())
                .refundType(r.getRefundType())
                .amount(r.getAmount())
                .refundedGatewayFee(r.getRefundedGatewayFee())
                .currency(r.getCurrency())
                .reason(r.getReason())
                .status(r.getStatus())
                .providerRefundId(r.getProviderRefundId())
                .providerStatus(r.getProviderStatus())
                .rejectionReason(r.getRejectionReason())
                .failureReason(r.getFailureReason())
                .approvedAt(r.getApprovedAt())
                .processedAt(r.getProcessedAt())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
