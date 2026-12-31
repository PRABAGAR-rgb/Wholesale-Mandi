package com.freshbulk.service;

import com.freshbulk.entity.InventoryReservation;
import com.freshbulk.repository.InventoryReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Releases unconfirmed wholesale order inventory reservations once their configured reservation window expires.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationExpiryScheduler {

    private final InventoryReservationRepository reservationRepository;
    private final OrderService orderService;

    @Scheduled(cron = "${app.order.reservation-expiry-cron:0 */10 * * * *}", zone = "Asia/Kolkata")
    public void releaseExpiredOrderReservations() {
        List<InventoryReservation> expired = reservationRepository.findExpiredUnconfirmedReservations(Instant.now());
        if (expired.isEmpty()) {
            return;
        }
        for (InventoryReservation r : expired) {
            try {
                orderService.expirePlacedOrder(r.getOrder().getId());
            } catch (Exception ex) {
                log.warn("Failed expiring unconfirmed order {}: {}", r.getOrderNumber(), ex.getMessage());
            }
        }
    }
}
