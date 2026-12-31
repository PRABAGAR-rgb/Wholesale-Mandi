package com.freshbulk.repository;

import com.freshbulk.entity.PurchaseOrderHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseOrderHistoryRepository extends JpaRepository<PurchaseOrderHistory, Long> {

    @EntityGraph(attributePaths = {"actor"})
    List<PurchaseOrderHistory> findByPurchaseOrderIdOrderByCreatedAtAsc(Long purchaseOrderId);
}
