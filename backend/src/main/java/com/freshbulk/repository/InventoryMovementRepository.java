package com.freshbulk.repository;

import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.enums.InventoryMovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    List<InventoryMovement> findByInventoryBatchIdOrderByCreatedAtDesc(Long inventoryBatchId);

    Page<InventoryMovement> findByInventoryBatchIdOrderByCreatedAtDesc(Long inventoryBatchId, Pageable pageable);

    @EntityGraph(attributePaths = {"inventoryBatch", "inventoryBatch.product", "inventoryBatch.supplier", "performedBy"})
    @Query("""
            SELECT m FROM InventoryMovement m
            JOIN m.inventoryBatch b
            JOIN b.product p
            WHERE (:supplierId IS NULL OR p.supplier.id = :supplierId)
              AND (:productId IS NULL OR p.id = :productId)
              AND (:batchId IS NULL OR b.id = :batchId)
              AND (:movementType IS NULL OR m.movementType = :movementType)
              AND (:fromInstant IS NULL OR m.createdAt >= :fromInstant)
              AND (:toInstant IS NULL OR m.createdAt <= :toInstant)
            ORDER BY m.createdAt DESC, m.id DESC
            """)
    Page<InventoryMovement> searchMovements(
            @Param("supplierId") Long supplierId,
            @Param("productId") Long productId,
            @Param("batchId") Long batchId,
            @Param("movementType") InventoryMovementType movementType,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable
    );
}
