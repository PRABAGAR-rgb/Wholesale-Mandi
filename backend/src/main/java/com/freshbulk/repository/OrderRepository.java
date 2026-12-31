package com.freshbulk.repository;

import com.freshbulk.entity.Order;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.OrderPriority;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNumber(String orderNumber);

    @EntityGraph(attributePaths = {"customer", "deliveryZone", "deliverySlot"})
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"customer", "deliveryZone", "deliverySlot"})
    @Query("SELECT o FROM Order o WHERE o.orderNumber = :orderNumber")
    Optional<Order> findByOrderNumberWithDetails(@Param("orderNumber") String orderNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    List<Order> findByCustomerId(Long customerId);

    Page<Order> findByCustomerIdOrderByPlacedAtDesc(Long customerId, Pageable pageable);

    @Query("""
            SELECT o FROM Order o
            WHERE o.customer.id = :customerId
              AND (:status IS NULL OR o.orderStatus = :status)
              AND (:search IS NULL OR LOWER(o.orderNumber) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromInstant IS NULL OR o.placedAt >= :fromInstant)
              AND (:toInstant IS NULL OR o.placedAt <= :toInstant)
            ORDER BY o.placedAt DESC
            """)
    Page<Order> searchCustomerOrders(
            @Param("customerId") Long customerId,
            @Param("status") OrderStatus status,
            @Param("search") String search,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"customer", "deliveryZone", "deliverySlot"})
    @Query("""
            SELECT o FROM Order o
            WHERE (:status IS NULL OR o.orderStatus = :status)
              AND (:paymentStatus IS NULL OR o.paymentStatus = :paymentStatus)
              AND (:deliveryMethod IS NULL OR o.deliveryMethod = :deliveryMethod)
              AND (:search IS NULL OR LOWER(o.orderNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customer.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customer.email) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromInstant IS NULL OR o.placedAt >= :fromInstant)
              AND (:toInstant IS NULL OR o.placedAt <= :toInstant)
            ORDER BY o.placedAt DESC
            """)
    Page<Order> searchAdminOrders(
            @Param("status") OrderStatus status,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("deliveryMethod") DeliveryMethod deliveryMethod,
            @Param("search") String search,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable
    );

    List<Order> findByOrderStatus(OrderStatus orderStatus);

    Page<Order> findByOrderStatus(OrderStatus orderStatus, Pageable pageable);

    Page<Order> findByPlacedAtBetweenOrderByPlacedAtDesc(Instant start, Instant end, Pageable pageable);

    List<Order> findByPlacedAtBetweenOrderByPlacedAtDesc(Instant start, Instant end);

    long countByScheduledDeliveryDateAndDeliverySlotIdAndOrderStatusNotIn(
            LocalDate scheduledDeliveryDate,
            Long deliverySlotId,
            Collection<OrderStatus> excludedStatuses
    );

    long countByOrderStatus(OrderStatus status);

    long countByOrderStatusIn(Collection<OrderStatus> statuses);

    long countByCustomerIdAndOrderStatusIn(Long customerId, Collection<OrderStatus> statuses);

    long countByCustomerId(Long customerId);

    @EntityGraph(attributePaths = {"customer", "deliveryZone", "deliverySlot"})
    @Query("""
            SELECT DISTINCT o FROM Order o
            LEFT JOIN o.fulfillments f
            WHERE (:status IS NULL OR o.orderStatus = :status)
              AND (:paymentStatus IS NULL OR o.paymentStatus = :paymentStatus)
              AND (:deliveryMethod IS NULL OR o.deliveryMethod = :deliveryMethod)
              AND (:customerId IS NULL OR o.customer.id = :customerId)
              AND (:supplierId IS NULL OR f.supplier.id = :supplierId)
              AND (:priority IS NULL OR o.priority = :priority)
              AND (:issueFlag IS NULL OR o.issueFlag = :issueFlag)
              AND (:delayedOnly = FALSE OR (o.fulfillmentDeadline IS NOT NULL AND o.fulfillmentDeadline < :now AND o.orderStatus NOT IN ('DELIVERED','CANCELLED','REJECTED','EXPIRED')))
              AND (:search IS NULL OR LOWER(o.orderNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customer.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customer.email) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromInstant IS NULL OR o.placedAt >= :fromInstant)
              AND (:toInstant IS NULL OR o.placedAt <= :toInstant)
            ORDER BY o.placedAt DESC
            """)
    Page<Order> searchAdminOrdersAdvanced(
            @Param("status") OrderStatus status,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("deliveryMethod") DeliveryMethod deliveryMethod,
            @Param("customerId") Long customerId,
            @Param("supplierId") Long supplierId,
            @Param("priority") OrderPriority priority,
            @Param("issueFlag") Boolean issueFlag,
            @Param("delayedOnly") boolean delayedOnly,
            @Param("now") Instant now,
            @Param("search") String search,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable
    );
}
