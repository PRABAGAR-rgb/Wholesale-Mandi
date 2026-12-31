package com.freshbulk.forecasting.service;

import com.freshbulk.config.AnalyticsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ForecastScheduler {

    private final DemandForecastService demandForecastService;
    private final PriceForecastService priceForecastService;
    private final AnalyticsProperties analyticsProperties;

    @Scheduled(cron = "${app.analytics.forecast-cron:0 15 2 * * *}")
    public void runScheduledForecasts() {
        if (!analyticsProperties.isForecastingEnabled()) {
            return;
        }
        try {
            demandForecastService.generateDemandForecasts(analyticsProperties.getForecastDefaultHorizonDays(), null);
            priceForecastService.generatePriceForecasts(analyticsProperties.getForecastDefaultHorizonDays(), null);
        } catch (Exception ex) {
            log.error("Scheduled forecast run failed: {}", ex.getMessage());
        }
    }
}
