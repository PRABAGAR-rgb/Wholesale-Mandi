package com.freshbulk.repository;

import com.freshbulk.entity.InventoryReservationItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InventoryReservationItemRepository extends JpaRepository<InventoryReservationItem, Long> {

    List<InventoryReservationItem> findByReservationId(Long reservationId);

    @Query("""
            SELECT iri FROM InventoryReservationItem iri
            WHERE iri.reservation.order.id = :orderId
              AND iri.orderItem.supplier.id = :supplierId
              AND iri.itemStatus = 'RESERVED'
            """)
    List<InventoryReservationItem> findReservedByOrderIdAndSupplierId(
            @Param("orderId") Long orderId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
            SELECT iri FROM InventoryReservationItem iri
            WHERE iri.reservation.order.id = :orderId
              AND iri.itemStatus = 'RESERVED'
            """)
    List<InventoryReservationItem> findReservedByOrderId(@Param("orderId") Long orderId);
}
