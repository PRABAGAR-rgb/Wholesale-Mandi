package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.payment")
public class PaymentProperties {

    private boolean gatewayEnabled = false;
    private String mode = "test";
    private String keyId = "";
    private String keySecret = "";
    private String webhookSecret = "";
    private String currency = "INR";
    private int expiryMinutes = 15;
    private String reconciliationCron = "0 */30 * * * *";
}
