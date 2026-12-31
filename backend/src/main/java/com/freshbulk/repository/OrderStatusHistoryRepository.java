package com.freshbulk.repository;

import com.freshbulk.entity.OrderStatusHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {

    @EntityGraph(attributePaths = {"changedBy", "fulfillment", "fulfillment.supplier"})
    List<OrderStatusHistory> findByOrderIdOrderByCreatedAtAsc(Long orderId);

    @EntityGraph(attributePaths = {"changedBy"})
    List<OrderStatusHistory> findByOrderIdAndInternalFalseOrderByCreatedAtAsc(Long orderId);
}
