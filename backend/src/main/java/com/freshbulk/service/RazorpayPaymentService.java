package com.freshbulk.service;

import com.freshbulk.config.PaymentProperties;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.PaymentPhase8Dtos;
import com.freshbulk.entity.InventoryReservation;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.Payment;
import com.freshbulk.entity.PaymentAttempt;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ReservationStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.InventoryReservationRepository;
import com.freshbulk.repository.OrderRepository;
import com.freshbulk.repository.OrderStatusHistoryRepository;
import com.freshbulk.repository.PaymentAttemptRepository;
import com.freshbulk.repository.PaymentRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Orchestrates Razorpay order creation, retry handling, authoritative signature + gateway verification,
 * reservation confirmation, invoice creation, and transactional email notifications.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RazorpayPaymentService {

    private final PaymentProperties paymentProperties;
    private final RazorpayGatewayService razorpayGatewayService;
    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final InventoryReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final InvoiceService invoiceService;
    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final ErpAuditService erpAuditService;

    @Transactional
    public PaymentPhase8Dtos.RazorpayCheckoutOrderResponse createOrRetryOrder(
            Long orderId,
            Long customerUserId,
            HttpServletRequest httpRequest
    ) {
        if (!paymentProperties.isGatewayEnabled()) {
            throw new BadRequestException("Online payment gateway is disabled by platform configuration.");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!order.getCustomer().getId().equals(customerUserId)) {
            throw new ForbiddenActionException("You are not authorized to pay for this order.");
        }
        if (order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.EXPIRED || order.getOrderStatus() == OrderStatus.REJECTED) {
            throw new BadRequestException("Order " + order.getOrderNumber() + " is no longer eligible for online payment.");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID || order.getPaymentStatus() == PaymentStatus.CAPTURED) {
            throw new BadRequestException("Order " + order.getOrderNumber() + " is already paid.");
        }

        // Verify inventory reservation is still valid before creating an online payment attempt
        InventoryReservation reservation = reservationRepository.findByOrderId(order.getId()).orElse(null);
        if (reservation != null && reservation.getReservationStatus() == ReservationStatus.RELEASED) {
            throw new BadRequestException("Inventory reservation for this order has expired or been released. Please place a new order.");
        }

        List<Payment> existingPayments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId);
        Payment payment = existingPayments.stream()
                .filter(p -> "RAZORPAY".equalsIgnoreCase(p.getPaymentProvider()) || p.getPaymentMethod() == PaymentMethod.RAZORPAY_ONLINE)
                .findFirst()
                .orElseGet(() -> {
                    Payment created = new Payment();
                    created.setOrder(order);
                    created.setCustomer(order.getCustomer());
                    created.setPaymentReference("PAY-" + order.getOrderNumber());
                    created.setPaymentProvider("RAZORPAY");
                    created.setPaymentMethod(PaymentMethod.RAZORPAY_ONLINE);
                    created.setPaymentStatus(PaymentStatus.CREATED);
                    created.setAmount(order.getTotalAmount());
                    created.setExpectedAmount(order.getTotalAmount());
                    created.setCurrency(paymentProperties.getCurrency());
                    return created;
                });

        if (payment.getPaymentStatus() == PaymentStatus.CAPTURED || payment.getPaymentStatus() == PaymentStatus.PAID) {
            throw new BadRequestException("Payment is already captured for order " + order.getOrderNumber());
        }

        int nextAttemptNum = attemptRepository.findTopByOrderIdOrderByAttemptNumberDesc(orderId)
                .map(a -> a.getAttemptNumber() + 1)
                .orElse(1);

        String receiptRef = order.getOrderNumber() + "-A" + nextAttemptNum;
        RazorpayGatewayService.GatewayOrderResult gwOrder = razorpayGatewayService.createOrder(
                order.getTotalAmount(),
                paymentProperties.getCurrency(),
                receiptRef
        );

        Instant expiresAt = Instant.now().plus(paymentProperties.getExpiryMinutes(), ChronoUnit.MINUTES);
        payment.setProviderOrderId(gwOrder.providerOrderId());
        payment.setTransactionReference(gwOrder.providerOrderId());
        payment.setPaymentStatus(PaymentStatus.CREATED);
        payment.setExpectedAmount(order.getTotalAmount());
        payment.setAmount(order.getTotalAmount());
        payment.setExpiresAt(expiresAt);
        payment.setFailureReason(null);
        payment = paymentRepository.save(payment);

        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setOrder(order);
        attempt.setPayment(payment);
        attempt.setAttemptNumber(nextAttemptNum);
        attempt.setProviderOrderId(gwOrder.providerOrderId());
        attempt.setPaymentMethod(PaymentMethod.RAZORPAY_ONLINE);
        attempt.setStatus(PaymentStatus.CREATED);
        attempt.setAmount(order.getTotalAmount());
        attempt.setCurrency(paymentProperties.getCurrency());
        attempt.setExpiresAt(expiresAt);
        attemptRepository.save(attempt);

        emailNotificationService.queueErpNotification(
                order.getCustomer(),
                EmailType.PAYMENT_INITIATED,
                "PAY-INIT-" + gwOrder.providerOrderId(),
                "Arun Wholesale Mandi - Payment Initiated for " + order.getOrderNumber(),
                "Online payment session created for wholesale order " + order.getOrderNumber() + ".",
                payment.getPaymentReference(),
                "CREATED",
                "Amount: INR " + order.getTotalAmount() + " | Valid until: " + expiresAt,
                "/orders/" + order.getId()
        );

        erpAuditService.record(
                customerUserId,
                "CUSTOMER",
                "RAZORPAY_ORDER_CREATED",
                "PAYMENT",
                payment.getId(),
                null,
                Map.of("orderNumber", order.getOrderNumber(), "providerOrderId", gwOrder.providerOrderId(), "attempt", nextAttemptNum),
                "Initiated Razorpay checkout order",
                httpRequest
        );

        return PaymentPhase8Dtos.RazorpayCheckoutOrderResponse.builder()
                .paymentId(payment.getId())
                .paymentReference(payment.getPaymentReference())
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .providerOrderId(gwOrder.providerOrderId())
                .razorpayKeyId(paymentProperties.getKeyId())
                .amountInPaise(gwOrder.amountInPaise())
                .amount(order.getTotalAmount())
                .currency(paymentProperties.getCurrency())
                .mode(paymentProperties.getMode())
                .businessName("Arun Wholesale Mandi")
                .customerName(order.getCustomer().getFullName())
                .customerEmail(order.getCustomer().getEmail())
                .customerPhone(order.getCustomer().getPhoneNumber())
                .expiresAt(expiresAt)
                .status(payment.getPaymentStatus())
                .build();
    }

    @Transactional
    public PaymentPhase8Dtos.GatewayPaymentDto verifyPayment(
            PaymentPhase8Dtos.VerifyRazorpayPaymentRequest req,
            Long customerUserId,
            HttpServletRequest httpRequest
    ) {
        Order order = orderRepository.findById(req.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + req.getOrderId()));
        if (!order.getCustomer().getId().equals(customerUserId)) {
            throw new ForbiddenActionException("You are not authorized to verify payment for this order.");
        }

        Payment payment = req.getPaymentId() != null
                ? paymentRepository.findByIdForUpdate(req.getPaymentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + req.getPaymentId()))
                : paymentRepository.findByProviderOrderIdForUpdate(req.getRazorpayOrderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment order record not found"));

        if (!payment.getOrder().getId().equals(order.getId())) {
            throw new ForbiddenActionException("Payment record does not belong to order " + order.getOrderNumber());
        }

        // Idempotent guard if webhook or earlier retry already captured it
        if ((payment.getPaymentStatus() == PaymentStatus.CAPTURED || payment.getPaymentStatus() == PaymentStatus.PAID)
                && req.getRazorpayPaymentId().equals(payment.getProviderPaymentId())) {
            return toGatewayDto(payment);
        }

        String effectiveProviderOrderId = StringUtils.hasText(req.getRazorpayOrderId())
                ? req.getRazorpayOrderId().trim()
                : payment.getProviderOrderId();
        if (!StringUtils.hasText(effectiveProviderOrderId) || !effectiveProviderOrderId.equals(payment.getProviderOrderId())) {
            throw new BadRequestException("Razorpay order ID mismatch for payment verification.");
        }

        boolean signatureValid = razorpayGatewayService.verifyPaymentSignature(
                effectiveProviderOrderId,
                req.getRazorpayPaymentId().trim(),
                req.getRazorpaySignature().trim()
        );
        if (!signatureValid) {
            recordFailedVerification(payment, effectiveProviderOrderId, req.getRazorpayPaymentId(), "SIGNATURE_INVALID", "HMAC payment signature check failed.");
            throw new BadRequestException("Payment signature verification failed. Order remains unpaid.");
        }

        RazorpayGatewayService.GatewayPaymentDetails gwDetails =
                razorpayGatewayService.fetchPayment(req.getRazorpayPaymentId().trim());

        long expectedPaise = order.getTotalAmount().multiply(new BigDecimal("100")).setScale(0, RoundingMode.HALF_UP).longValueExact();
        if (gwDetails.amountInPaise() != expectedPaise) {
            recordFailedVerification(payment, effectiveProviderOrderId, gwDetails.providerPaymentId(), "AMOUNT_MISMATCH",
                    "Paid paise " + gwDetails.amountInPaise() + " != expected " + expectedPaise);
            throw new BadRequestException("Gateway payment amount mismatch detected.");
        }
        if (!paymentProperties.getCurrency().equalsIgnoreCase(gwDetails.currency())) {
            recordFailedVerification(payment, effectiveProviderOrderId, gwDetails.providerPaymentId(), "CURRENCY_MISMATCH",
                    "Currency mismatch: " + gwDetails.currency());
            throw new BadRequestException("Gateway payment currency mismatch detected.");
        }

        markPaymentCaptured(
                payment,
                gwDetails.providerPaymentId(),
                gwDetails.amountInPaise(),
                gwDetails.feeInPaise(),
                gwDetails.captured(),
                true,
                customerUserId,
                "CUSTOMER",
                httpRequest
        );
        return toGatewayDto(paymentRepository.findById(payment.getId()).orElse(payment));
    }

    @Transactional
    public void markPaymentCaptured(
            Payment payment,
            String providerPaymentId,
            long amountInPaise,
            long feeInPaise,
            boolean captured,
            boolean signatureVerified,
            Long actorUserId,
            String actorRole,
            HttpServletRequest httpRequest
    ) {
        if (payment.getPaymentStatus() == PaymentStatus.CAPTURED || payment.getPaymentStatus() == PaymentStatus.PAID) {
            return; // Idempotent guard against duplicate webhook + redirect verification
        }
        BigDecimal amountInr = BigDecimal.valueOf(amountInPaise).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal feeInr = BigDecimal.valueOf(feeInPaise).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        Instant now = Instant.now();

        payment.setProviderPaymentId(providerPaymentId);
        payment.setTransactionReference(providerPaymentId);
        payment.setAuthorizedAmount(amountInr);
        if (captured) {
            payment.setCapturedAmount(amountInr);
            payment.setPaymentStatus(PaymentStatus.CAPTURED);
            payment.setCapturedAt(now);
            payment.setPaidAt(now);
        } else {
            payment.setPaymentStatus(PaymentStatus.AUTHORIZED);
        }
        payment.setGatewayFee(feeInr);
        payment.setVerifiedAt(now);
        payment.setFailureReason(null);
        paymentRepository.save(payment);

        attemptRepository.findByProviderOrderId(payment.getProviderOrderId()).ifPresent(att -> {
            att.setProviderPaymentId(providerPaymentId);
            att.setSignatureVerified(signatureVerified);
            att.setStatus(payment.getPaymentStatus());
            attemptRepository.save(att);
        });

        Order order = payment.getOrder();
        if (captured) {
            order.setPaymentStatus(PaymentStatus.PAID);
            if (order.getOrderStatus() == OrderStatus.PLACED || order.getOrderStatus() == OrderStatus.PENDING) {
                order.setOrderStatus(OrderStatus.CONFIRMED);
                order.setConfirmedAt(now);
            }
            orderRepository.save(order);

            reservationRepository.findByOrderId(order.getId()).ifPresent(res -> {
                if (res.getReservationStatus() == ReservationStatus.RESERVED) {
                    res.setExpiresAt(null);
                    reservationRepository.save(res);
                }
            });

            OrderStatusHistory h = new OrderStatusHistory();
            h.setOrder(order);
            h.setPreviousStatus(OrderStatus.PLACED);
            h.setNewStatus(order.getOrderStatus());
            h.setActorRole(actorRole);
            h.setChangedBy(actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null);
            h.setReason("PAYMENT_CAPTURED");
            h.setCustomerVisibleMessage("Online payment verified (" + providerPaymentId + "). Order confirmed.");
            h.setRemarks("Razorpay payment captured: INR " + amountInr);
            h.setInternal(false);
            statusHistoryRepository.save(h);

            // Generate immutable official GST/Bill-of-Supply invoice immediately
            invoiceService.ensureInvoiceEntityForOrder(order.getId(), actorUserId);

            emailNotificationService.queueErpNotification(
                    order.getCustomer(),
                    EmailType.PAYMENT_SUCCESSFUL,
                    "PAY-OK-" + payment.getId() + "-" + providerPaymentId,
                    "Arun Wholesale Mandi - Payment Successful (" + order.getOrderNumber() + ")",
                    "We received your online payment of INR " + amountInr + " for order " + order.getOrderNumber() + ".",
                    providerPaymentId,
                    "PAID",
                    "Order Status: " + order.getOrderStatus().name() + " | Invoice is available in your account.",
                    "/customer/payments"
            );
            notificationService.notifyUser(
                    order.getCustomer(),
                    "Payment Successful: " + order.getOrderNumber(),
                    "Online payment of INR " + amountInr + " verified. Invoice generated.",
                    NotificationType.PAYMENT_UPDATE,
                    "ORDER",
                    order.getId()
            );
            notificationService.notifyAdmins(
                    "Online Payment Captured: " + order.getOrderNumber(),
                    order.getCustomer().getFullName() + " paid INR " + amountInr + " online (" + providerPaymentId + ").",
                    NotificationType.PAYMENT_UPDATE,
                    "PAYMENT",
                    payment.getId()
            );
        }

        erpAuditService.record(
                actorUserId,
                actorRole,
                captured ? "PAYMENT_CAPTURED" : "PAYMENT_AUTHORIZED",
                "PAYMENT",
                payment.getId(),
                null,
                Map.of("providerPaymentId", providerPaymentId, "amount", amountInr, "fee", feeInr),
                "Razorpay payment state updated",
                httpRequest
        );
    }

    @Transactional
    public void processWebhookPaymentEvent(
            String providerOrderId,
            String providerPaymentId,
            long amountInPaise,
            long feeInPaise,
            boolean captured
    ) {
        if (!StringUtils.hasText(providerOrderId) && !StringUtils.hasText(providerPaymentId)) {
            return;
        }
        Payment payment = StringUtils.hasText(providerOrderId)
                ? paymentRepository.findByProviderOrderIdForUpdate(providerOrderId).orElse(null)
                : null;
        long resolvedAmountPaise = amountInPaise;
        long resolvedFeePaise = feeInPaise;
        boolean resolvedCaptured = captured;
        String resolvedPaymentId = providerPaymentId;

        if (payment == null && StringUtils.hasText(providerPaymentId)) {
            RazorpayGatewayService.GatewayPaymentDetails details = razorpayGatewayService.fetchPayment(providerPaymentId);
            payment = paymentRepository.findByProviderOrderIdForUpdate(details.providerOrderId()).orElse(null);
            resolvedAmountPaise = details.amountInPaise();
            resolvedFeePaise = details.feeInPaise();
            resolvedCaptured = details.captured();
            resolvedPaymentId = details.providerPaymentId();
        }
        if (payment == null) {
            return;
        }
        long fallbackPaise = payment.getAmount().movePointRight(2).longValue();
        markPaymentCaptured(
                payment,
                resolvedPaymentId != null ? resolvedPaymentId : payment.getProviderPaymentId(),
                resolvedAmountPaise > 0 ? resolvedAmountPaise : fallbackPaise,
                resolvedFeePaise,
                resolvedCaptured,
                true,
                null,
                "WEBHOOK",
                null
        );
    }

    @Transactional
    public void markPaymentFailedByProvider(
            String providerOrderId,
            String providerPaymentId,
            String errorCode,
            String errorDescription
    ) {
        if (!StringUtils.hasText(providerOrderId)) {
            return;
        }
        paymentRepository.findByProviderOrderIdForUpdate(providerOrderId).ifPresent(payment -> {
            if (payment.getPaymentStatus() == PaymentStatus.CAPTURED || payment.getPaymentStatus() == PaymentStatus.PAID) {
                return;
            }
            recordFailedVerification(payment, providerOrderId, providerPaymentId, errorCode, errorDescription);
            Order order = payment.getOrder();
            order.setPaymentStatus(PaymentStatus.FAILED);
            orderRepository.save(order);

            emailNotificationService.queueErpNotification(
                    order.getCustomer(),
                    EmailType.PAYMENT_FAILED,
                    "PAY-FAIL-" + providerOrderId + "-" + System.currentTimeMillis(),
                    "Arun Wholesale Mandi - Payment Failed (" + order.getOrderNumber() + ")",
                    "Your online payment attempt for wholesale order " + order.getOrderNumber() + " could not be completed.",
                    payment.getPaymentReference(),
                    "FAILED",
                    StringUtils.hasText(errorDescription) ? errorDescription : "You can safely retry payment from My Orders.",
                    "/customer/orders/" + order.getId()
            );
        });
    }

    private void recordFailedVerification(
            Payment payment,
            String providerOrderId,
            String providerPaymentId,
            String code,
            String reason
    ) {
        payment.setPaymentStatus(PaymentStatus.FAILED);
        payment.setFailureReason(reason != null && reason.length() > 490 ? reason.substring(0, 490) : reason);
        paymentRepository.save(payment);

        attemptRepository.findByProviderOrderId(providerOrderId).ifPresent(att -> {
            att.setProviderPaymentId(providerPaymentId);
            att.setStatus(PaymentStatus.FAILED);
            att.setFailureCode(code);
            att.setFailureReason(payment.getFailureReason());
            attemptRepository.save(att);
        });
    }

    @Transactional(readOnly = true)
    public PaymentPhase8Dtos.GatewayPaymentDto getPaymentStatus(Long paymentId, Long requesterId, boolean isAdmin) {
        Payment p = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        if (!isAdmin && !p.getOrder().getCustomer().getId().equals(requesterId)) {
            throw new ForbiddenActionException("Not authorized to access this payment record.");
        }
        return toGatewayDto(p);
    }

    @Transactional(readOnly = true)
    public List<PaymentPhase8Dtos.GatewayPaymentDto> getOrderPayments(Long orderId, Long requesterId, boolean isAdmin) {
        Order o = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!isAdmin && !o.getCustomer().getId().equals(requesterId)) {
            throw new ForbiddenActionException("Not authorized to access payments for this order.");
        }
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .map(this::toGatewayDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentPhase8Dtos.GatewayPaymentDto> getCustomerPayments(Long customerId, int page, int size) {
        Page<Payment> p = paymentRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, PageRequest.of(page, size));
        return PagedResponse.from(p.map(this::toGatewayDto));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentPhase8Dtos.GatewayPaymentDto> searchAdminPayments(
            PaymentStatus status,
            PaymentMethod method,
            String provider,
            String search,
            int page,
            int size
    ) {
        Page<Payment> p = paymentRepository.searchGatewayPayments(
                status,
                method,
                StringUtils.hasText(provider) ? provider.trim().toUpperCase() : null,
                StringUtils.hasText(search) ? search.trim() : null,
                PageRequest.of(page, size)
        );
        return PagedResponse.from(p.map(this::toGatewayDto));
    }

    public PaymentPhase8Dtos.GatewayPaymentDto toGatewayDto(Payment p) {
        List<PaymentPhase8Dtos.PaymentAttemptDto> attempts = attemptRepository.findByPaymentIdOrderByCreatedAtDesc(p.getId())
                .stream()
                .map(a -> PaymentPhase8Dtos.PaymentAttemptDto.builder()
                        .id(a.getId())
                        .attemptNumber(a.getAttemptNumber())
                        .providerOrderId(a.getProviderOrderId())
                        .providerPaymentId(a.getProviderPaymentId())
                        .paymentMethod(a.getPaymentMethod())
                        .status(a.getStatus())
                        .amount(a.getAmount())
                        .signatureVerified(a.isSignatureVerified())
                        .failureCode(a.getFailureCode())
                        .failureReason(a.getFailureReason())
                        .createdAt(a.getCreatedAt())
                        .build())
                .toList();

        return PaymentPhase8Dtos.GatewayPaymentDto.builder()
                .id(p.getId())
                .paymentReference(p.getPaymentReference())
                .orderId(p.getOrder().getId())
                .orderNumber(p.getOrder().getOrderNumber())
                .customerId(p.getOrder().getCustomer().getId())
                .customerName(p.getOrder().getCustomer().getFullName())
                .paymentMethod(p.getPaymentMethod())
                .paymentProvider(p.getPaymentProvider())
                .providerOrderId(p.getProviderOrderId())
                .providerPaymentId(p.getProviderPaymentId())
                .currency(p.getCurrency())
                .expectedAmount(p.getExpectedAmount() != null ? p.getExpectedAmount() : p.getAmount())
                .authorizedAmount(p.getAuthorizedAmount())
                .capturedAmount(p.getCapturedAmount())
                .refundedAmount(p.getRefundedAmount())
                .gatewayFee(p.getGatewayFee())
                .paymentStatus(p.getPaymentStatus())
                .failureReason(p.getFailureReason())
                .verifiedAt(p.getVerifiedAt())
                .capturedAt(p.getCapturedAt())
                .expiresAt(p.getExpiresAt())
                .createdAt(p.getCreatedAt())
                .attempts(attempts)
                .build();
    }
}
