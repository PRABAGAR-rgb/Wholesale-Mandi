package com.freshbulk.repository;

import com.freshbulk.entity.Refund;
import com.freshbulk.enums.RefundStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    @EntityGraph(attributePaths = {"order", "payment", "customer", "customerReturn"})
    Optional<Refund> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Refund r WHERE r.id = :id")
    Optional<Refund> findByIdForUpdate(@Param("id") Long id);

    Optional<Refund> findByIdempotencyKey(String idempotencyKey);
    Optional<Refund> findByProviderRefundId(String providerRefundId);

    @EntityGraph(attributePaths = {"order", "payment"})
    Page<Refund> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "payment", "customer"})
    Page<Refund> findByStatusOrderByCreatedAtDesc(RefundStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "payment", "customer"})
    Page<Refund> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0) FROM Refund r
            WHERE r.payment.id = :paymentId
              AND r.status IN :statuses
            """)
    BigDecimal sumRefundedAmountByPaymentAndStatuses(
            @Param("paymentId") Long paymentId,
            @Param("statuses") List<RefundStatus> statuses
    );
}
