package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.analytics")
public class AnalyticsProperties {
    private String timezone = "Asia/Kolkata";
    private boolean forecastingEnabled = true;
    private int forecastMinHistoryDays = 7;
    private int forecastHistoryWindowDays = 90;
    private int forecastDefaultHorizonDays = 7;
    private int forecastMaxHorizonDays = 30;
    private String forecastScheduleCron = "0 0 2 * * *";
    private boolean smartAlertsEnabled = true;
    private int alertCooldownMinutes = 360;
    private int alertCooldownHours = 6;
    private double velocityFastMinDailyKg = 50.0;
    private double velocityMediumMinDailyKg = 10.0;
    private int minSupplierObservations = 3;
    private boolean scheduledReportsEnabled = false;
    private String reportDir = "./reports";
    private int reportRetentionDays = 30;
    private boolean aiAssistantEnabled = false;
    private String aiProvider = "";
    private String aiApiKey = "";
    private String aiModel = "";
    private int aiRequestTimeoutSeconds = 30;
}
