package com.freshbulk.repository;

import com.freshbulk.entity.BusinessExpense;
import com.freshbulk.enums.ExpenseApprovalStatus;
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
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BusinessExpenseRepository extends JpaRepository<BusinessExpense, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT be FROM BusinessExpense be WHERE be.id = :id")
    Optional<BusinessExpense> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"category", "createdBy", "approvedBy", "relatedOrder", "relatedPurchaseOrder"})
    @Query("SELECT be FROM BusinessExpense be WHERE be.id = :id")
    Optional<BusinessExpense> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"category", "createdBy", "approvedBy"})
    @Query("""
            SELECT be FROM BusinessExpense be
            WHERE (:categoryId IS NULL OR be.category.id = :categoryId)
              AND (:status IS NULL OR be.approvalStatus = :status)
              AND (:fromDate IS NULL OR be.expenseDate >= :fromDate)
              AND (:toDate IS NULL OR be.expenseDate <= :toDate)
              AND (:search IS NULL OR LOWER(be.expenseReference) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(be.description) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY be.expenseDate DESC, be.id DESC
            """)
    Page<BusinessExpense> searchExpenses(
            @Param("categoryId") Long categoryId,
            @Param("status") ExpenseApprovalStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(be.amount), 0)
            FROM BusinessExpense be
            WHERE be.approvalStatus IN :postedStatuses
              AND be.expenseDate BETWEEN :fromDate AND :toDate
            """)
    BigDecimal sumPostedExpensesBetween(
            @Param("postedStatuses") Collection<ExpenseApprovalStatus> postedStatuses,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @EntityGraph(attributePaths = {"category"})
    List<BusinessExpense> findByApprovalStatusInAndExpenseDateBetween(
            Collection<ExpenseApprovalStatus> statuses,
            LocalDate fromDate,
            LocalDate toDate
    );
}
