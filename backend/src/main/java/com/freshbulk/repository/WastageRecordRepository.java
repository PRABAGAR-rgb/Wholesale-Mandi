package com.freshbulk.repository;

import com.freshbulk.entity.WastageRecord;
import com.freshbulk.enums.WastageApprovalStatus;
import com.freshbulk.enums.WastageReason;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface WastageRecordRepository extends JpaRepository<WastageRecord, Long> {

    @EntityGraph(attributePaths = {"product", "inventoryBatch", "supplier", "recordedBy"})
    @Query("""
            SELECT w FROM WastageRecord w
            WHERE (:supplierId IS NULL OR w.supplier.id = :supplierId)
              AND (:productId IS NULL OR w.product.id = :productId)
              AND (:reason IS NULL OR w.reason = :reason)
              AND (:fromDate IS NULL OR w.wastageDate >= :fromDate)
              AND (:toDate IS NULL OR w.wastageDate <= :toDate)
            ORDER BY w.wastageDate DESC, w.createdAt DESC
            """)
    Page<WastageRecord> searchWastage(
            @Param("supplierId") Long supplierId,
            @Param("productId") Long productId,
            @Param("reason") WastageReason reason,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(w.estimatedCostImpact), 0)
            FROM WastageRecord w
            WHERE w.approvalStatus = 'APPROVED'
              AND (:supplierId IS NULL OR w.supplier.id = :supplierId)
              AND (:fromDate IS NULL OR w.wastageDate >= :fromDate)
              AND (:toDate IS NULL OR w.wastageDate <= :toDate)
            """)
    BigDecimal sumEstimatedCostImpact(
            @Param("supplierId") Long supplierId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WastageRecord w WHERE w.id = :id")
    java.util.Optional<WastageRecord> findByIdForUpdate(@Param("id") Long id);

    Page<WastageRecord> findByApprovalStatusOrderByWastageDateDescIdDesc(WastageApprovalStatus approvalStatus, Pageable pageable);
}
