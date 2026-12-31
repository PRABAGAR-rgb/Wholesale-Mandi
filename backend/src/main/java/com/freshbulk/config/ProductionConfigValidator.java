package com.freshbulk.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

/**
 * Fails startup cleanly in staging or production profiles if essential secrets are missing or weak.
 */
@Slf4j
@Component
@Profile({"prod", "staging"})
@RequiredArgsConstructor
public class ProductionConfigValidator {

    @Value("${app.jwt.secret:}")
    private String jwtSecret;

    @Value("${spring.datasource.password:}")
    private String dbPassword;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.payment.gateway-enabled:false}")
    private boolean paymentGatewayEnabled;

    @Value("${app.payment.key-id:}")
    private String razorpayKeyId;

    @Value("${app.payment.key-secret:}")
    private String razorpayKeySecret;

    @PostConstruct
    public void validateProductionSecrets() {
        if (!StringUtils.hasText(jwtSecret) || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("Production security check failed: JWT_SECRET must be set and >= 32 bytes.");
        }
        if (!StringUtils.hasText(dbPassword)) {
            throw new IllegalStateException("Production security check failed: DB_PASSWORD must be provided via environment.");
        }
        if (mailEnabled && (!StringUtils.hasText(mailUsername) || !StringUtils.hasText(mailPassword))) {
            throw new IllegalStateException("Production security check failed: MAIL_USERNAME and MAIL_PASSWORD are required when MAIL_ENABLED=true.");
        }
        if (paymentGatewayEnabled && (!StringUtils.hasText(razorpayKeyId) || !StringUtils.hasText(razorpayKeySecret))) {
            throw new IllegalStateException("Production security check failed: Razorpay credentials are required when PAYMENT_GATEWAY_ENABLED=true.");
        }
        log.info("Validated required staging/production configuration secrets cleanly.");
    }
}
