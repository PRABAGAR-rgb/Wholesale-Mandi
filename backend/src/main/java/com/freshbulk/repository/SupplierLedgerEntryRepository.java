package com.freshbulk.repository;

import com.freshbulk.entity.SupplierLedgerEntry;
import com.freshbulk.enums.SupplierLedgerEntryType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface SupplierLedgerEntryRepository extends JpaRepository<SupplierLedgerEntry, Long> {

    boolean existsByGoodsReceiptIdAndEntryType(Long goodsReceiptId, SupplierLedgerEntryType entryType);

    boolean existsByBusinessPaymentIdAndEntryType(Long businessPaymentId, SupplierLedgerEntryType entryType);

    boolean existsByReversedEntryId(Long reversedEntryId);

    @EntityGraph(attributePaths = {"supplier", "purchaseOrder", "goodsReceipt", "businessPayment", "createdBy"})
    @Query("""
            SELECT e FROM SupplierLedgerEntry e
            WHERE (:supplierId IS NULL OR e.supplier.id = :supplierId)
              AND (:fromDate IS NULL OR e.transactionDate >= :fromDate)
              AND (:toDate IS NULL OR e.transactionDate <= :toDate)
              AND (:entryType IS NULL OR e.entryType = :entryType)
            ORDER BY e.transactionDate DESC, e.id DESC
            """)
    Page<SupplierLedgerEntry> searchLedger(
            @Param("supplierId") Long supplierId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("entryType") SupplierLedgerEntryType entryType,
            Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(e.payableAmount) - SUM(e.paymentAmount) - SUM(e.adjustmentAmount), 0) FROM SupplierLedgerEntry e WHERE e.supplier.id = :supplierId")
    BigDecimal calculateOutstandingPayable(@Param("supplierId") Long supplierId);

    @Query("SELECT COALESCE(SUM(e.payableAmount) - SUM(e.paymentAmount) - SUM(e.adjustmentAmount), 0) FROM SupplierLedgerEntry e")
    BigDecimal calculateTotalOutstandingPayables();

    List<SupplierLedgerEntry> findBySupplierIdOrderByTransactionDateAscIdAsc(Long supplierId);
}
