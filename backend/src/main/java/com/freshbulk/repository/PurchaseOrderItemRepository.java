package com.freshbulk.repository;

import com.freshbulk.entity.PurchaseOrderItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseOrderItemRepository extends JpaRepository<PurchaseOrderItem, Long> {

    @EntityGraph(attributePaths = {"product"})
    List<PurchaseOrderItem> findByPurchaseOrderIdOrderByIdAsc(Long purchaseOrderId);

    void deleteByPurchaseOrderId(Long purchaseOrderId);
}
