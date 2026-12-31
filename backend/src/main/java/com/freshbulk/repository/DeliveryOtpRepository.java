package com.freshbulk.repository;

import com.freshbulk.entity.DeliveryOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface DeliveryOtpRepository extends JpaRepository<DeliveryOtp, Long> {
    Optional<DeliveryOtp> findTopByDeliveryIdOrderByCreatedAtDesc(Long deliveryId);

    @Query("""
            SELECT o FROM DeliveryOtp o
            WHERE o.delivery.id = :deliveryId
              AND o.consumedAt IS NULL
              AND o.invalidatedAt IS NULL
            ORDER BY o.createdAt DESC
            """)
    Optional<DeliveryOtp> findActiveOtp(@Param("deliveryId") Long deliveryId);

    @Modifying
    @Query("""
            UPDATE DeliveryOtp o
            SET o.invalidatedAt = :now
            WHERE o.delivery.id = :deliveryId
              AND o.consumedAt IS NULL
              AND o.invalidatedAt IS NULL
            """)
    int invalidateActiveOtps(@Param("deliveryId") Long deliveryId, @Param("now") Instant now);
}
