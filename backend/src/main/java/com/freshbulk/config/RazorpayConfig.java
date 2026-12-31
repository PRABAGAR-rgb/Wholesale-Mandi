package com.freshbulk.config;

import com.razorpay.RazorpayClient;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Validates Razorpay payment gateway settings and exposes at most one shared RazorpayClient instance when enabled.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class RazorpayConfig {

    private final PaymentProperties paymentProperties;

    @PostConstruct
    public void validateConfiguration() {
        if (!paymentProperties.isGatewayEnabled()) {
            log.info("Online payment gateway disabled (PAYMENT_GATEWAY_ENABLED=false); COD and approved business credit active.");
            return;
        }
        if (!StringUtils.hasText(paymentProperties.getKeyId()) || !StringUtils.hasText(paymentProperties.getKeySecret())) {
            throw new IllegalStateException("PAYMENT_GATEWAY_ENABLED=true requires RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }
        if ("live".equalsIgnoreCase(paymentProperties.getMode()) && paymentProperties.getKeyId().startsWith("rzp_test_")) {
            throw new IllegalStateException("Invalid configuration: test key ID supplied under live Razorpay mode.");
        }
        log.info("Razorpay gateway configured in {} mode (currency={}, webhookConfigured={})",
                paymentProperties.getMode(),
                paymentProperties.getCurrency(),
                StringUtils.hasText(paymentProperties.getWebhookSecret()));
    }

    @Bean
    public RazorpayClientHolder razorpayClientHolder() throws Exception {
        if (!paymentProperties.isGatewayEnabled()) {
            return new RazorpayClientHolder(null);
        }
        return new RazorpayClientHolder(new RazorpayClient(paymentProperties.getKeyId(), paymentProperties.getKeySecret()));
    }

    public record RazorpayClientHolder(RazorpayClient client) {}
}
