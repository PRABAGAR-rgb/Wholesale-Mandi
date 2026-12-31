package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.entity.PaymentWebhookEvent;
import com.freshbulk.repository.PaymentWebhookEventRepository;
import com.freshbulk.service.RazorpayGatewayService;
import com.freshbulk.service.RazorpayPaymentService;
import com.freshbulk.service.RefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/payments/razorpay")
@RequiredArgsConstructor
@Tag(name = "Razorpay Webhook", description = "Verified idempotent webhook ingestion for asynchronous Razorpay events")
public class RazorpayWebhookController {

    private final RazorpayGatewayService razorpayGatewayService;
    private final RazorpayPaymentService razorpayPaymentService;
    private final RefundService refundService;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final JsonMapper jsonMapper;

    @PostMapping("/webhook")
    @Operation(summary = "Receive and verify asynchronous Razorpay payment and refund webhooks")
    public ResponseEntity<ApiResponse<Map<String, String>>> handleWebhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String headerEventId
    ) {
        if (!StringUtils.hasText(signature) || !razorpayGatewayService.verifyWebhookSignature(rawPayload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Invalid Razorpay webhook signature"));
        }

        JsonNode root;
        try {
            root = jsonMapper.readTree(rawPayload);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Malformed webhook JSON"));
        }

        String eventType = root.path("event").asString("");
        JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
        JsonNode refundEntity = root.path("payload").path("refund").path("entity");
        JsonNode orderEntity = root.path("payload").path("order").path("entity");

        String providerPaymentId = textOrNull(paymentEntity, "id");
        String providerOrderId = StringUtils.hasText(textOrNull(paymentEntity, "order_id"))
                ? textOrNull(paymentEntity, "order_id")
                : textOrNull(orderEntity, "id");
        String providerRefundId = textOrNull(refundEntity, "id");
        String eventId = StringUtils.hasText(headerEventId)
                ? headerEventId.trim()
                : (eventType + ":" + (providerPaymentId != null ? providerPaymentId : providerRefundId != null ? providerRefundId : String.valueOf(rawPayload.hashCode())));

        if (webhookEventRepository.existsByProviderEventId(eventId)) {
            return ResponseEntity.ok(ApiResponse.ok("Duplicate webhook acknowledged", Map.of("eventId", eventId, "status", "DUPLICATE")));
        }

        PaymentWebhookEvent eventLog = new PaymentWebhookEvent();
        eventLog.setProvider("RAZORPAY");
        eventLog.setProviderEventId(eventId);
        eventLog.setEventType(eventType);
        eventLog.setProviderOrderId(providerOrderId);
        eventLog.setProviderPaymentId(providerPaymentId);
        eventLog.setSignatureValid(true);
        eventLog.setProcessingStatus("PROCESSING");
        eventLog.setRedactedPayload(redactSensitiveFields(rawPayload));
        try {
            eventLog = webhookEventRepository.saveAndFlush(eventLog);
        } catch (DataIntegrityViolationException dup) {
            return ResponseEntity.ok(ApiResponse.ok("Concurrent duplicate webhook ignored", Map.of("eventId", eventId, "status", "DUPLICATE")));
        }

        try {
            switch (eventType) {
                case "payment.captured", "order.paid" -> razorpayPaymentService.processWebhookPaymentEvent(
                        providerOrderId,
                        providerPaymentId,
                        paymentEntity.path("amount").asLong(0L),
                        paymentEntity.path("fee").asLong(0L),
                        true
                );
                case "payment.authorized" -> razorpayPaymentService.processWebhookPaymentEvent(
                        providerOrderId,
                        providerPaymentId,
                        paymentEntity.path("amount").asLong(0L),
                        paymentEntity.path("fee").asLong(0L),
                        false
                );
                case "payment.failed" -> razorpayPaymentService.markPaymentFailedByProvider(
                        providerOrderId,
                        providerPaymentId,
                        textOrNull(paymentEntity, "error_code"),
                        textOrNull(paymentEntity, "error_description")
                );
                case "refund.processed", "refund.created" -> refundService.handleWebhookRefundUpdate(
                        providerRefundId,
                        textOrNull(refundEntity, "status"),
                        "refund.processed".equals(eventType) || "processed".equalsIgnoreCase(textOrNull(refundEntity, "status"))
                );
                case "refund.failed" -> refundService.handleWebhookRefundUpdate(providerRefundId, "failed", false);
                default -> eventLog.setProcessingNotes("Unhandled webhook event ignored safely.");
            }
            eventLog.setProcessingStatus("PROCESSED");
            eventLog.setProcessedAt(Instant.now());
        } catch (Exception ex) {
            eventLog.setProcessingStatus("FAILED");
            eventLog.setProcessingNotes(ex.getMessage() != null && ex.getMessage().length() > 480
                    ? ex.getMessage().substring(0, 480) : ex.getMessage());
            log.warn("Webhook {} processing failed: {}", eventId, ex.getMessage());
        }
        webhookEventRepository.save(eventLog);
        return ResponseEntity.ok(ApiResponse.ok("Webhook processed", Map.of("eventId", eventId, "status", eventLog.getProcessingStatus())));
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        String s = node.get(field).asString("");
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private String redactSensitiveFields(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("(?i)\"(email|contact|card|vpa)\"\\s*:\\s*\"[^\"]*\"", "\"$1\":\"[REDACTED]\"");
        return cleaned.length() > 3800 ? cleaned.substring(0, 3800) : cleaned;
    }
}
