package com.freshbulk.repository;

import com.freshbulk.entity.CustomerLedgerEntry;
import com.freshbulk.enums.CustomerLedgerEntryType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface CustomerLedgerEntryRepository extends JpaRepository<CustomerLedgerEntry, Long> {

    boolean existsByOrderIdAndEntryType(Long orderId, CustomerLedgerEntryType entryType);

    boolean existsByBusinessPaymentIdAndEntryType(Long businessPaymentId, CustomerLedgerEntryType entryType);

    boolean existsByReversedEntryId(Long reversedEntryId);

    @EntityGraph(attributePaths = {"customer", "order", "businessPayment", "createdBy"})
    @Query("""
            SELECT e FROM CustomerLedgerEntry e
            WHERE (:customerId IS NULL OR e.customer.id = :customerId)
              AND (:fromDate IS NULL OR e.transactionDate >= :fromDate)
              AND (:toDate IS NULL OR e.transactionDate <= :toDate)
              AND (:entryType IS NULL OR e.entryType = :entryType)
            ORDER BY e.transactionDate DESC, e.id DESC
            """)
    Page<CustomerLedgerEntry> searchLedger(
            @Param("customerId") Long customerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("entryType") CustomerLedgerEntryType entryType,
            Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(e.debitAmount) - SUM(e.creditAmount), 0) FROM CustomerLedgerEntry e WHERE e.customer.id = :customerId")
    BigDecimal calculateOutstandingBalance(@Param("customerId") Long customerId);

    @Query("SELECT COALESCE(SUM(e.debitAmount) - SUM(e.creditAmount), 0) FROM CustomerLedgerEntry e")
    BigDecimal calculateTotalOutstandingReceivables();

    @Query("""
            SELECT COALESCE(SUM(e.debitAmount), 0)
            FROM CustomerLedgerEntry e
            WHERE e.customer.id = :customerId
              AND e.dueDate IS NOT NULL
              AND e.dueDate < :asOfDate
              AND e.entryType IN ('OPENING_BALANCE', 'CREDIT_SALE')
            """)
    BigDecimal sumDueDebitsBeforeDate(@Param("customerId") Long customerId, @Param("asOfDate") LocalDate asOfDate);

    List<CustomerLedgerEntry> findByCustomerIdOrderByTransactionDateAscIdAsc(Long customerId);
}
