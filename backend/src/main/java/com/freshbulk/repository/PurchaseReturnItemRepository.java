package com.freshbulk.repository;

import com.freshbulk.entity.PurchaseReturnItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PurchaseReturnItemRepository extends JpaRepository<PurchaseReturnItem, Long> {

    @EntityGraph(attributePaths = {"goodsReceiptItem", "product", "inventoryBatch"})
    List<PurchaseReturnItem> findByPurchaseReturnIdOrderByIdAsc(Long purchaseReturnId);

    @Query("""
            SELECT COALESCE(SUM(pri.returnedQuantity), 0)
            FROM PurchaseReturnItem pri
            WHERE pri.goodsReceiptItem.id = :grnItemId
              AND pri.purchaseReturn.status <> 'CANCELLED'
            """)
    BigDecimal sumReturnedForGrnItem(@Param("grnItemId") Long grnItemId);
}
