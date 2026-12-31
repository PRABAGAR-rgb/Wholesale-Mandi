package com.freshbulk.repository;

import com.freshbulk.entity.GoodsReceipt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, Long> {

    Optional<GoodsReceipt> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = {"purchaseOrder", "supplier", "receivedBy"})
    @Query("SELECT g FROM GoodsReceipt g WHERE g.id = :id")
    Optional<GoodsReceipt> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"purchaseOrder", "supplier", "receivedBy"})
    @Query("""
            SELECT g FROM GoodsReceipt g
            WHERE (:supplierId IS NULL OR g.supplier.id = :supplierId)
              AND (:purchaseOrderId IS NULL OR g.purchaseOrder.id = :purchaseOrderId)
              AND (:fromDate IS NULL OR g.receivedDate >= :fromDate)
              AND (:toDate IS NULL OR g.receivedDate <= :toDate)
              AND (:search IS NULL OR LOWER(g.grnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(g.purchaseOrder.poNumber) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY g.receivedDate DESC, g.id DESC
            """)
    Page<GoodsReceipt> searchGoodsReceipts(
            @Param("supplierId") Long supplierId,
            @Param("purchaseOrderId") Long purchaseOrderId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("search") String search,
            Pageable pageable
    );

    List<GoodsReceipt> findByPurchaseOrderIdOrderByCreatedAtDesc(Long purchaseOrderId);

    List<GoodsReceipt> findBySupplierIdOrderByReceivedDateDesc(Long supplierId);
}
