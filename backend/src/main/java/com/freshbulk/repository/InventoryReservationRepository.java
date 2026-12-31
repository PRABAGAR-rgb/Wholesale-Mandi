package com.freshbulk.repository;

import com.freshbulk.entity.InventoryReservation;
import com.freshbulk.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, Long> {

    Optional<InventoryReservation> findByOrderId(Long orderId);

    @Query("""
            SELECT r FROM InventoryReservation r
            JOIN FETCH r.order o
            WHERE r.reservationStatus = com.freshbulk.enums.ReservationStatus.RESERVED
              AND r.expiresAt IS NOT NULL
              AND r.expiresAt <= :now
              AND o.orderStatus IN (com.freshbulk.enums.OrderStatus.PLACED, com.freshbulk.enums.OrderStatus.PENDING)
            """)
    List<InventoryReservation> findExpiredUnconfirmedReservations(@Param("now") Instant now);
}
