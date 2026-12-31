package com.freshbulk.service;

import com.freshbulk.config.PaymentProperties;
import com.freshbulk.config.RazorpayConfig;
import com.freshbulk.exception.BadRequestException;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultRazorpayGatewayService implements RazorpayGatewayService {

    private final RazorpayConfig.RazorpayClientHolder clientHolder;
    private final PaymentProperties paymentProperties;

    private RazorpayClient requireClient() {
        if (!paymentProperties.isGatewayEnabled() || clientHolder.client() == null) {
            throw new BadRequestException("Online payment gateway is currently disabled.");
        }
        return clientHolder.client();
    }

    public static long toPaise(BigDecimal amountInInr) {
        if (amountInInr == null || amountInInr.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Payment amount must be positive.");
        }
        return amountInInr.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    public static BigDecimal fromPaise(long paise) {
        return BigDecimal.valueOf(paise).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public GatewayOrderResult createOrder(BigDecimal amountInInr, String currency, String receiptReference) {
        RazorpayClient client = requireClient();
        long paise = toPaise(amountInInr);
        try {
            JSONObject options = new JSONObject();
            options.put("amount", paise);
            options.put("currency", StringUtils.hasText(currency) ? currency : paymentProperties.getCurrency());
            options.put("receipt", receiptReference);
            options.put("payment_capture", 1);

            com.razorpay.Order order = client.orders.create(options);
            return new GatewayOrderResult(
                    order.get("id"),
                    paise,
                    String.valueOf(order.get("currency")),
                    String.valueOf(order.get("status"))
            );
        } catch (RazorpayException ex) {
            log.error("Failed to create Razorpay order for receipt={}", receiptReference, ex);
            throw new BadRequestException("Unable to initialize online payment order: " + ex.getMessage());
        }
    }

    @Override
    public boolean verifyPaymentSignature(String providerOrderId, String providerPaymentId, String signature) {
        if (!StringUtils.hasText(paymentProperties.getKeySecret())
                || !StringUtils.hasText(providerOrderId)
                || !StringUtils.hasText(providerPaymentId)
                || !StringUtils.hasText(signature)) {
            return false;
        }
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", providerOrderId);
            attributes.put("razorpay_payment_id", providerPaymentId);
            attributes.put("razorpay_signature", signature);
            boolean sdkValid = Utils.verifyPaymentSignature(attributes, paymentProperties.getKeySecret());
            if (!sdkValid) {
                return false;
            }
            String expected = hmacSha256Hex(providerOrderId + "|" + providerPaymentId, paymentProperties.getKeySecret());
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            log.warn("Payment signature verification error for order={}", providerOrderId);
            return false;
        }
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String webhookSignature) {
        if (!StringUtils.hasText(paymentProperties.getWebhookSecret())
                || !StringUtils.hasText(rawPayload)
                || !StringUtils.hasText(webhookSignature)) {
            return false;
        }
        try {
            boolean sdkValid = Utils.verifyWebhookSignature(rawPayload, webhookSignature, paymentProperties.getWebhookSecret());
            if (!sdkValid) {
                return false;
            }
            String expected = hmacSha256Hex(rawPayload, paymentProperties.getWebhookSecret());
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    webhookSignature.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            log.warn("Webhook signature verification error");
            return false;
        }
    }

    @Override
    public GatewayPaymentDetails fetchPayment(String providerPaymentId) {
        RazorpayClient client = requireClient();
        try {
            com.razorpay.Payment p = client.payments.fetch(providerPaymentId);
            long amt = p.has("amount") ? ((Number) p.get("amount")).longValue() : 0L;
            long fee = p.has("fee") && p.get("fee") != JSONObject.NULL ? ((Number) p.get("fee")).longValue() : 0L;
            String status = String.valueOf(p.get("status"));
            boolean captured = Boolean.TRUE.equals(p.get("captured")) || "captured".equalsIgnoreCase(status);
            String orderId = p.has("order_id") && p.get("order_id") != JSONObject.NULL ? String.valueOf(p.get("order_id")) : null;
            return new GatewayPaymentDetails(
                    p.get("id"),
                    orderId,
                    status,
                    amt,
                    fee,
                    String.valueOf(p.get("currency")),
                    captured
            );
        } catch (RazorpayException ex) {
            throw new BadRequestException("Unable to verify payment with gateway: " + ex.getMessage());
        }
    }

    @Override
    public GatewayOrderResult fetchOrder(String providerOrderId) {
        RazorpayClient client = requireClient();
        try {
            com.razorpay.Order order = client.orders.fetch(providerOrderId);
            long amt = order.has("amount") ? ((Number) order.get("amount")).longValue() : 0L;
            return new GatewayOrderResult(
                    order.get("id"),
                    amt,
                    String.valueOf(order.get("currency")),
                    String.valueOf(order.get("status"))
            );
        } catch (RazorpayException ex) {
            throw new BadRequestException("Unable to fetch provider order: " + ex.getMessage());
        }
    }

    @Override
    public GatewayRefundResult createRefund(String providerPaymentId, BigDecimal amountInInr, String notes) {
        RazorpayClient client = requireClient();
        long paise = toPaise(amountInInr);
        try {
            JSONObject req = new JSONObject();
            req.put("amount", paise);
            if (StringUtils.hasText(notes)) {
                JSONObject noteObj = new JSONObject();
                noteObj.put("reason", notes);
                req.put("notes", noteObj);
            }
            com.razorpay.Refund refund = client.payments.refund(providerPaymentId, req);
            long refAmt = refund.has("amount") ? ((Number) refund.get("amount")).longValue() : paise;
            return new GatewayRefundResult(
                    refund.get("id"),
                    refAmt,
                    String.valueOf(refund.get("status"))
            );
        } catch (RazorpayException ex) {
            log.error("Razorpay refund creation failed for payment={}", providerPaymentId, ex);
            throw new BadRequestException("Gateway refund failed: " + ex.getMessage());
        }
    }

    public static String hmacSha256Hex(String data, String secret) throws Exception {
        Mac sha256Hmac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        sha256Hmac.init(secretKey);
        byte[] bytes = sha256Hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
