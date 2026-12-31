package com.freshbulk.repository;

import com.freshbulk.entity.QuotationRequest;
import com.freshbulk.enums.QuotationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuotationRequestRepository extends JpaRepository<QuotationRequest, Long> {

    @EntityGraph(attributePaths = {"customer", "convertedOrder", "reviewedBy"})
    @Query("SELECT q FROM QuotationRequest q WHERE q.id = :id")
    Optional<QuotationRequest> findByIdWithDetails(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM QuotationRequest q WHERE q.id = :id")
    Optional<QuotationRequest> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"customer"})
    @Query("""
            SELECT q FROM QuotationRequest q
            WHERE (:customerId IS NULL OR q.customer.id = :customerId)
              AND (:status IS NULL OR q.status = :status)
              AND (:search IS NULL OR LOWER(q.quoteNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(q.customer.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(q.customer.email) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY q.createdAt DESC
            """)
    Page<QuotationRequest> searchQuotations(
            @Param("customerId") Long customerId,
            @Param("status") QuotationStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("SELECT q FROM QuotationRequest q WHERE q.status IN :statuses AND q.validUntil IS NOT NULL AND q.validUntil < :now")
    List<QuotationRequest> findExpiredQuotations(@Param("statuses") Collection<QuotationStatus> statuses, @Param("now") Instant now);

    long countByStatusIn(Collection<QuotationStatus> statuses);
}
