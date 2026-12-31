package com.freshbulk.scheduler;

import com.freshbulk.service.InventoryExpiryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled perishable vegetable expiry monitor (default cron: 00:15 Asia/Kolkata).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryExpiryScheduler {

    private final InventoryExpiryService expiryService;

    @Scheduled(cron = "${app.inventory.expiry-check-cron:0 15 0 * * *}",
            zone = "${app.inventory.business-timezone:Asia/Kolkata}")
    public void runDailyExpirySweep() {
        try {
            expiryService.processExpiryAndAlerts();
        } catch (Exception ex) {
            log.error("Inventory expiry sweep encountered an error: {}", ex.getMessage());
        }
    }
}
