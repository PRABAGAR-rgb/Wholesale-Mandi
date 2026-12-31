package com.freshbulk.repository;

import com.freshbulk.entity.OrderItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @EntityGraph(attributePaths = {"product", "supplier", "fulfillment"})
    List<OrderItem> findByOrderIdOrderByIdAsc(Long orderId);

    @EntityGraph(attributePaths = {"product"})
    List<OrderItem> findByOrderIdInOrderByOrderIdAscIdAsc(Collection<Long> orderIds);

    List<OrderItem> findByOrderId(Long orderId);

    @EntityGraph(attributePaths = {"product", "order", "fulfillment"})
    List<OrderItem> findByOrderIdAndSupplierIdOrderByIdAsc(Long orderId, Long supplierId);

    @EntityGraph(attributePaths = {"product", "fulfillment"})
    List<OrderItem> findByFulfillmentIdOrderByIdAsc(Long fulfillmentId);

    Page<OrderItem> findBySupplierIdOrderByCreatedAtDesc(Long supplierId, Pageable pageable);
}
