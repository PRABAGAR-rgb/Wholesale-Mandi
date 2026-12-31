package com.freshbulk.repository;

import com.freshbulk.entity.Delivery;
import com.freshbulk.enums.DeliveryStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    @EntityGraph(attributePaths = {"order", "order.customer", "deliveryPartner", "deliveryPartner.user", "deliveryZone", "deliverySlot"})
    Optional<Delivery> findById(Long id);

    Optional<Delivery> findByTrackingNumber(String trackingNumber);

    List<Delivery> findByOrderId(Long orderId);

    @EntityGraph(attributePaths = {"order", "order.customer", "deliveryPartner", "deliveryPartner.user", "deliveryZone", "deliverySlot"})
    Optional<Delivery> findTopByOrderIdOrderByCreatedAtDesc(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Delivery d WHERE d.id = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"order", "order.customer", "deliveryZone", "deliverySlot"})
    Page<Delivery> findByDeliveryPartnerIdOrderByCreatedAtDesc(Long deliveryPartnerId, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "order.customer", "deliveryPartner", "deliveryPartner.user", "deliveryZone", "deliverySlot"})
    List<Delivery> findByDeliveryPartnerIdOrderByCreatedAtDesc(Long deliveryPartnerId);

    @EntityGraph(attributePaths = {"order", "order.customer", "deliveryPartner", "deliveryPartner.user", "deliveryZone", "deliverySlot"})
    @Query("""
            SELECT d FROM Delivery d
            WHERE (:status IS NULL OR d.deliveryStatus = :status)
              AND (:partnerId IS NULL OR d.deliveryPartner.id = :partnerId)
              AND (:unassignedOnly = false OR d.deliveryPartner IS NULL)
              AND (:search IS NULL OR LOWER(d.trackingNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(d.order.orderNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(d.order.customer.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY d.createdAt DESC
            """)
    Page<Delivery> searchDeliveries(
            @Param("status") DeliveryStatus status,
            @Param("partnerId") Long partnerId,
            @Param("unassignedOnly") boolean unassignedOnly,
            @Param("search") String search,
            Pageable pageable
    );

    long countByDeliveryStatus(DeliveryStatus status);

    long countByDeliveryPartnerIdAndDeliveryStatusIn(Long partnerId, List<DeliveryStatus> statuses);
}
