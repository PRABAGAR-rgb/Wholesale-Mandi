package com.freshbulk.repository;

import com.freshbulk.entity.OrderFulfillment;
import com.freshbulk.enums.FulfillmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderFulfillmentRepository extends JpaRepository<OrderFulfillment, Long> {

    @EntityGraph(attributePaths = {"order", "order.customer", "supplier"})
    List<OrderFulfillment> findByOrderIdOrderByIdAsc(Long orderId);

    @EntityGraph(attributePaths = {"order", "order.customer", "supplier"})
    Optional<OrderFulfillment> findByIdAndSupplierId(Long id, Long supplierId);

    @EntityGraph(attributePaths = {"order", "order.customer", "supplier"})
    Optional<OrderFulfillment> findByFulfillmentNumber(String fulfillmentNumber);

    @EntityGraph(attributePaths = {"order", "order.customer"})
    @Query("""
            SELECT f FROM OrderFulfillment f
            WHERE f.supplier.id = :supplierId
              AND (:status IS NULL OR f.fulfillmentStatus = :status)
              AND (:search IS NULL OR LOWER(f.order.orderNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(f.fulfillmentNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(f.order.customer.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY f.order.placedAt DESC
            """)
    Page<OrderFulfillment> searchSupplierFulfillments(
            @Param("supplierId") Long supplierId,
            @Param("status") FulfillmentStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    long countBySupplierIdAndFulfillmentStatusIn(Long supplierId, Collection<FulfillmentStatus> statuses);
}
