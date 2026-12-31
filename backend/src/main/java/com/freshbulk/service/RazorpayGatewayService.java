package com.freshbulk.service;

import java.math.BigDecimal;

/**
 * Abstraction over Razorpay SDK gateway calls enabling live Test Mode execution
 * alongside deterministic isolated test verification without real financial charges.
 */
public interface RazorpayGatewayService {

    record GatewayOrderResult(String providerOrderId, long amountInPaise, String currency, String status) {}

    record GatewayPaymentDetails(
            String providerPaymentId,
            String providerOrderId,
            String status,
            long amountInPaise,
            long feeInPaise,
            String currency,
            boolean captured
    ) {}

    record GatewayRefundResult(String providerRefundId, long amountInPaise, String status) {}

    GatewayOrderResult createOrder(BigDecimal amountInInr, String currency, String receiptReference);

    boolean verifyPaymentSignature(String providerOrderId, String providerPaymentId, String signature);

    boolean verifyWebhookSignature(String rawPayload, String webhookSignature);

    GatewayPaymentDetails fetchPayment(String providerPaymentId);

    GatewayOrderResult fetchOrder(String providerOrderId);

    GatewayRefundResult createRefund(String providerPaymentId, BigDecimal amountInInr, String notes);
}
