package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.inventory")
public class InventoryProperties {

    private String businessTimezone = "Asia/Kolkata";

    private int expiringSoonDays = 3;

    private String expiryCheckCron = "0 15 0 * * *";

    private BigDecimal defaultLowStockThreshold = new BigDecimal("10.000");

    private long alertEmailCooldownMinutes = 360L;
}
