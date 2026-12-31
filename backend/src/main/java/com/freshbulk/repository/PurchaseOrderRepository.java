package com.freshbulk.repository;

import com.freshbulk.entity.PurchaseOrder;
import com.freshbulk.enums.PurchaseStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    @EntityGraph(attributePaths = {"supplier", "supplier.user", "createdBy", "approvedBy"})
    @Query("SELECT po FROM PurchaseOrder po WHERE po.id = :id")
    Optional<PurchaseOrder> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT po FROM PurchaseOrder po WHERE po.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"supplier"})
    @Query("""
            SELECT po FROM PurchaseOrder po
            WHERE (:supplierId IS NULL OR po.supplier.id = :supplierId)
              AND (:status IS NULL OR po.purchaseStatus = :status)
              AND (:fromDate IS NULL OR po.purchaseDate >= :fromDate)
              AND (:toDate IS NULL OR po.purchaseDate <= :toDate)
              AND (:search IS NULL OR LOWER(po.poNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(po.supplier.supplierName) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY po.purchaseDate DESC, po.id DESC
            """)
    Page<PurchaseOrder> searchPurchaseOrders(
            @Param("supplierId") Long supplierId,
            @Param("status") PurchaseStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("search") String search,
            Pageable pageable
    );

    List<PurchaseOrder> findBySupplierIdOrderByPurchaseDateDesc(Long supplierId);

    List<PurchaseOrder> findByPurchaseDateBetweenOrderByPurchaseDateAsc(LocalDate fromDate, LocalDate toDate);

    long countByPurchaseStatusIn(Collection<PurchaseStatus> statuses);
}
