package com.freshbulk.repository;

import com.freshbulk.entity.GoodsReceiptItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GoodsReceiptItemRepository extends JpaRepository<GoodsReceiptItem, Long> {

    @EntityGraph(attributePaths = {"product", "purchaseOrderItem", "inventoryBatch"})
    List<GoodsReceiptItem> findByGoodsReceiptIdOrderByIdAsc(Long goodsReceiptId);
}
