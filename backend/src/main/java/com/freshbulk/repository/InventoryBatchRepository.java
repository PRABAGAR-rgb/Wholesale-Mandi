package com.freshbulk.repository;

import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.enums.BatchStatus;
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
import java.util.List;
import java.util.Optional;

public interface InventoryBatchRepository extends JpaRepository<InventoryBatch, Long> {

    Optional<InventoryBatch> findByProductIdAndBatchNumber(Long productId, String batchNumber);

    List<InventoryBatch> findByProductIdOrderByExpiryDateAscReceivedDateAsc(Long productId);

    List<InventoryBatch> findByProductIdAndBatchStatus(Long productId, BatchStatus batchStatus);

    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE b.batchStatus = com.freshbulk.enums.BatchStatus.AVAILABLE
              AND b.expiryDate IS NOT NULL
              AND b.expiryDate BETWEEN :fromDate AND :toDate
            ORDER BY b.expiryDate ASC
            """)
    List<InventoryBatch> findNearingExpiryBatches(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE b.batchStatus = com.freshbulk.enums.BatchStatus.AVAILABLE
              AND b.expiryDate IS NOT NULL
              AND b.expiryDate < :today
            ORDER BY b.expiryDate ASC
            """)
    List<InventoryBatch> findExpiredBatches(@Param("today") LocalDate today);

    /**
     * FEFO (First Expired, First Out) eligible batches ordered by earliest non-null expiry date,
     * followed by non-expiring batches ordered by received date.
     */
    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE b.product.id = :productId
              AND b.batchStatus = com.freshbulk.enums.BatchStatus.AVAILABLE
              AND (b.availableQuantity - b.reservedQuantity) > 0
              AND (b.expiryDate IS NULL OR b.expiryDate >= :today)
            ORDER BY CASE WHEN b.expiryDate IS NULL THEN 1 ELSE 0 END ASC,
                     b.expiryDate ASC,
                     b.receivedDate ASC,
                     b.id ASC
            """)
    List<InventoryBatch> findEligibleFefoBatches(
            @Param("productId") Long productId,
            @Param("today") LocalDate today
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE b.product.id = :productId
              AND b.batchStatus IN (com.freshbulk.enums.BatchStatus.AVAILABLE, com.freshbulk.enums.BatchStatus.LOW_STOCK)
              AND (b.availableQuantity - b.reservedQuantity) > 0
              AND (b.expiryDate IS NULL OR b.expiryDate >= :today)
            ORDER BY CASE WHEN b.expiryDate IS NULL THEN 1 ELSE 0 END ASC,
                     b.expiryDate ASC,
                     b.receivedDate ASC,
                     b.id ASC
            """)
    List<InventoryBatch> findEligibleFefoBatchesForUpdate(
            @Param("productId") Long productId,
            @Param("today") LocalDate today
    );

    @Query("""
            SELECT COALESCE(SUM(b.availableQuantity - b.reservedQuantity), 0)
            FROM InventoryBatch b
            WHERE b.product.id = :productId
              AND b.batchStatus = com.freshbulk.enums.BatchStatus.AVAILABLE
              AND (b.expiryDate IS NULL OR b.expiryDate >= :today)
            """)
    BigDecimal calculateSellableStock(
            @Param("productId") Long productId,
            @Param("today") LocalDate today
    );

    @Query("""
            SELECT b.product.id, COALESCE(SUM(b.availableQuantity - b.reservedQuantity), 0)
            FROM InventoryBatch b
            WHERE b.product.id IN :productIds
              AND b.batchStatus = com.freshbulk.enums.BatchStatus.AVAILABLE
              AND (b.expiryDate IS NULL OR b.expiryDate >= :today)
            GROUP BY b.product.id
            """)
    List<Object[]> calculateSellableStockForProducts(
            @Param("productIds") List<Long> productIds,
            @Param("today") LocalDate today
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM InventoryBatch b WHERE b.id = :id")
    Optional<InventoryBatch> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"product", "product.category", "supplier"})
    @Query("SELECT b FROM InventoryBatch b WHERE b.id = :id")
    Optional<InventoryBatch> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"product", "product.category", "supplier"})
    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE (:supplierId IS NULL OR b.product.supplier.id = :supplierId)
              AND (:productId IS NULL OR b.product.id = :productId)
              AND (:batchStatus IS NULL OR b.batchStatus = :batchStatus)
              AND (:search IS NULL
                   OR LOWER(b.batchNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.product.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.product.sku) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY b.createdAt DESC, b.id DESC
            """)
    Page<InventoryBatch> searchBatches(
            @Param("supplierId") Long supplierId,
            @Param("productId") Long productId,
            @Param("batchStatus") BatchStatus batchStatus,
            @Param("search") String search,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"product", "product.category", "supplier"})
    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE (:supplierId IS NULL OR b.product.supplier.id = :supplierId)
              AND b.batchStatus IN (com.freshbulk.enums.BatchStatus.AVAILABLE, com.freshbulk.enums.BatchStatus.LOW_STOCK)
              AND (b.availableQuantity - b.reservedQuantity) > 0
              AND b.expiryDate IS NOT NULL
              AND b.expiryDate BETWEEN :fromDate AND :toDate
            ORDER BY b.expiryDate ASC
            """)
    List<InventoryBatch> findExpiringSoonForSupplier(
            @Param("supplierId") Long supplierId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @EntityGraph(attributePaths = {"product", "supplier", "supplier.user"})
    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE b.batchStatus IN (com.freshbulk.enums.BatchStatus.AVAILABLE, com.freshbulk.enums.BatchStatus.LOW_STOCK)
              AND b.expiryDate IS NOT NULL
              AND b.expiryDate < :today
              AND b.expiredProcessedAt IS NULL
            ORDER BY b.expiryDate ASC
            """)
    List<InventoryBatch> findUnprocessedExpiredBatches(@Param("today") LocalDate today);

    @EntityGraph(attributePaths = {"product", "supplier", "supplier.user"})
    @Query("""
            SELECT b FROM InventoryBatch b
            WHERE b.batchStatus IN (com.freshbulk.enums.BatchStatus.AVAILABLE, com.freshbulk.enums.BatchStatus.LOW_STOCK)
              AND (b.availableQuantity - b.reservedQuantity) > 0
              AND b.expiryDate IS NOT NULL
              AND b.expiryDate BETWEEN :fromDate AND :toDate
              AND b.expiryAlertSentAt IS NULL
            ORDER BY b.expiryDate ASC
            """)
    List<InventoryBatch> findUnalertedExpiringBatches(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );
}
