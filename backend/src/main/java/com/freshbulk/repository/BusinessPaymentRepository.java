package com.freshbulk.repository;

import com.freshbulk.entity.BusinessPayment;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.enums.PaymentVerificationStatus;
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
import java.util.Optional;

public interface BusinessPaymentRepository extends JpaRepository<BusinessPayment, Long> {

    Optional<BusinessPayment> findByPaymentReference(String paymentReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bp FROM BusinessPayment bp WHERE bp.id = :id")
    Optional<BusinessPayment> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"customer", "supplier", "recordedBy", "verifiedBy"})
    @Query("""
            SELECT bp FROM BusinessPayment bp
            WHERE (:partyType IS NULL OR bp.partyType = :partyType)
              AND (:customerId IS NULL OR bp.customer.id = :customerId)
              AND (:supplierId IS NULL OR bp.supplier.id = :supplierId)
              AND (:status IS NULL OR bp.verificationStatus = :status)
              AND (:fromDate IS NULL OR bp.paymentDate >= :fromDate)
              AND (:toDate IS NULL OR bp.paymentDate <= :toDate)
              AND (:search IS NULL OR LOWER(bp.paymentReference) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(bp.externalReference, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY bp.paymentDate DESC, bp.id DESC
            """)
    Page<BusinessPayment> searchPayments(
            @Param("partyType") PaymentPartyType partyType,
            @Param("customerId") Long customerId,
            @Param("supplierId") Long supplierId,
            @Param("status") PaymentVerificationStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(bp.amount), 0)
            FROM BusinessPayment bp
            WHERE bp.partyType = :partyType
              AND bp.verificationStatus = 'CONFIRMED'
              AND bp.paymentDate BETWEEN :fromDate AND :toDate
            """)
    BigDecimal sumConfirmedPaymentsBetween(
            @Param("partyType") PaymentPartyType partyType,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    boolean existsByExternalReferenceIgnoreCaseAndVerificationStatusNot(String externalReference, PaymentVerificationStatus excluded);
}
