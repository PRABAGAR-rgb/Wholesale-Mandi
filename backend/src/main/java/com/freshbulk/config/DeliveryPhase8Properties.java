package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.delivery")
public class DeliveryPhase8Properties {

    private int otpExpiryMinutes = 180;
    private int otpMaxAttempts = 5;
    private int otpResendCooldownSeconds = 60;
    private String otpSecret = "";
    private String proofDir = "./uploads/delivery-proofs";
    private int maxLocationHistoryPerDelivery = 200;
}
