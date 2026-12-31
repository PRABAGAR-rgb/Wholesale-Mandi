package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.order")
public class OrderProperties {

    private String businessTimezone = "Asia/Kolkata";

    private int quoteValidityMinutes = 15;

    private int placedReservationExpiryHours = 24;

    private String reservationExpiryCron = "0 */10 * * * *";

    private int idempotencyKeyHours = 24;

    private int maxScheduledDaysAhead = 7;

    private String selfPickupAddress = "Arun Wholesale Mandi Central Yard, Koyambedu Market Complex, Chennai, Tamil Nadu - 600092";
}
