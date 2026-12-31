package com.freshbulk.dto.phase8;

import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ReconciliationStatus;
import com.freshbulk.enums.RefundStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PaymentPhase8Dtos {

    private PaymentPhase8Dtos() {}

    @Data
    public static class CreateRazorpayOrderRequest {
        @NotNull
        private Long orderId;
    }

    @Data
    @Builder
    public static class RazorpayCheckoutOrderResponse {
        private Long paymentId;
        private String paymentReference;
        private Long orderId;
        private String orderNumber;
        private String providerOrderId;
        private String razorpayKeyId;
        private long amountInPaise;
        private BigDecimal amount;
        private String currency;
        private String mode;
        private String businessName;
        private String customerName;
        private String customerEmail;
        private String customerPhone;
        private Instant expiresAt;
        private PaymentStatus status;
    }

    @Data
    public static class VerifyRazorpayPaymentRequest {
        @NotNull
        private Long orderId;
        private Long paymentId;
        @NotBlank
        private String razorpayPaymentId;
        private String razorpayOrderId;
        @NotBlank
        private String razorpaySignature;
    }

    @Data
    @Builder
    public static class GatewayPaymentDto {
        private Long id;
        private String paymentReference;
        private Long orderId;
        private String orderNumber;
        private Long customerId;
        private String customerName;
        private PaymentMethod paymentMethod;
        private String paymentProvider;
        private String providerOrderId;
        private String providerPaymentId;
        private String currency;
        private BigDecimal expectedAmount;
        private BigDecimal authorizedAmount;
        private BigDecimal capturedAmount;
        private BigDecimal refundedAmount;
        private BigDecimal gatewayFee;
        private PaymentStatus paymentStatus;
        private String failureReason;
        private Instant verifiedAt;
        private Instant capturedAt;
        private Instant expiresAt;
        private Instant createdAt;
        private List<PaymentAttemptDto> attempts;
    }

    @Data
    @Builder
    public static class PaymentAttemptDto {
        private Long id;
        private int attemptNumber;
        private String providerOrderId;
        private String providerPaymentId;
        private PaymentMethod paymentMethod;
        private PaymentStatus status;
        private BigDecimal amount;
        private boolean signatureVerified;
        private String failureCode;
        private String failureReason;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class ReconciliationRecordDto {
        private Long id;
        private Long paymentId;
        private String paymentReference;
        private Long orderId;
        private String orderNumber;
        private BigDecimal internalAmount;
        private BigDecimal providerOrderAmount;
        private BigDecimal providerAuthorizedAmount;
        private BigDecimal providerCapturedAmount;
        private BigDecimal providerRefundedAmount;
        private PaymentStatus internalStatus;
        private String providerStatus;
        private String issueType;
        private ReconciliationStatus reconciliationStatus;
        private String notes;
        private Instant reconciledAt;
    }

    @Data
    public static class RequestRefundRequest {
        @NotNull
        private Long orderId;
        private Long customerReturnId;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal amount;
        @NotBlank
        @Size(max = 500)
        private String reason;
        @Size(max = 100)
        private String idempotencyKey;
    }

    @Data
    public static class RefundDecisionRequest {
        @Size(max = 500)
        private String notes;
        @Size(max = 500)
        private String reason;
    }

    @Data
    @Builder
    public static class RefundDto {
        private Long id;
        private String refundNumber;
        private Long orderId;
        private String orderNumber;
        private Long paymentId;
        private Long customerReturnId;
        private Long customerId;
        private String customerName;
        private String refundType;
        private BigDecimal amount;
        private BigDecimal refundedGatewayFee;
        private String currency;
        private String reason;
        private RefundStatus status;
        private String providerRefundId;
        private String providerStatus;
        private String rejectionReason;
        private String failureReason;
        private Instant approvedAt;
        private Instant processedAt;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class PaymentDashboardSummaryDto {
        private boolean gatewayEnabled;
        private String gatewayMode;
        private BigDecimal todaysOnlinePayments;
        private BigDecimal todaysCodCollections;
        private long pendingPaymentsCount;
        private long failedPaymentsCount;
        private BigDecimal totalCapturedAmount;
        private BigDecimal totalRefundedAmount;
        private long pendingRefundsCount;
        private BigDecimal totalGatewayFees;
        private long generatedInvoicesCount;
        private long reconciliationIssuesCount;
    }
}
