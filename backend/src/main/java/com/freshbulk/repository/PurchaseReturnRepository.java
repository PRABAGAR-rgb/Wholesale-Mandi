package com.freshbulk.repository;

import com.freshbulk.entity.PurchaseReturn;
import com.freshbulk.enums.PurchaseReturnStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pr FROM PurchaseReturn pr WHERE pr.id = :id")
    Optional<PurchaseReturn> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"supplier", "purchaseOrder", "goodsReceipt", "createdBy", "approvedBy"})
    @Query("SELECT pr FROM PurchaseReturn pr WHERE pr.id = :id")
    Optional<PurchaseReturn> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"supplier", "purchaseOrder", "goodsReceipt"})
    @Query("""
            SELECT pr FROM PurchaseReturn pr
            WHERE (:supplierId IS NULL OR pr.supplier.id = :supplierId)
              AND (:status IS NULL OR pr.status = :status)
              AND (:search IS NULL OR LOWER(pr.returnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(pr.purchaseOrder.poNumber) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY pr.createdAt DESC
            """)
    Page<PurchaseReturn> searchPurchaseReturns(
            @Param("supplierId") Long supplierId,
            @Param("status") PurchaseReturnStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
