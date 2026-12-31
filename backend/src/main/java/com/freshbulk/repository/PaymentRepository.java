package com.freshbulk.repository;

import com.freshbulk.entity.Payment;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"order", "customer"})
    Optional<Payment> findById(Long id);

    List<Payment> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    Optional<Payment> findByTransactionReference(String transactionReference);

    Optional<Payment> findByProviderOrderId(String providerOrderId);

    Optional<Payment> findByProviderPaymentId(String providerPaymentId);

    Optional<Payment> findByPaymentReference(String paymentReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.providerOrderId = :providerOrderId")
    Optional<Payment> findByProviderOrderIdForUpdate(@Param("providerOrderId") String providerOrderId);

    @EntityGraph(attributePaths = {"order"})
    Page<Payment> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "customer"})
    @Query("""
            SELECT p FROM Payment p
            WHERE (:status IS NULL OR p.paymentStatus = :status)
              AND (:method IS NULL OR p.paymentMethod = :method)
              AND (:provider IS NULL OR p.paymentProvider = :provider)
              AND (:search IS NULL OR LOWER(p.order.orderNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(p.paymentReference, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(p.providerOrderId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(p.providerPaymentId, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY p.createdAt DESC
            """)
    Page<Payment> searchGatewayPayments(
            @Param("status") PaymentStatus status,
            @Param("method") PaymentMethod method,
            @Param("provider") String provider,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT p FROM Payment p
            WHERE p.paymentProvider = 'RAZORPAY'
              AND p.paymentStatus IN :statuses
              AND (:cutoff IS NULL OR p.createdAt <= :cutoff)
            ORDER BY p.createdAt ASC
            """)
    List<Payment> findPendingGatewayPaymentsForReconciliation(
            @Param("statuses") List<PaymentStatus> statuses,
            @Param("cutoff") Instant cutoff
    );

    @Query("""
            SELECT COALESCE(SUM(p.capturedAmount), 0) FROM Payment p
            WHERE p.paymentProvider = 'RAZORPAY'
              AND p.paymentStatus IN (com.freshbulk.enums.PaymentStatus.CAPTURED, com.freshbulk.enums.PaymentStatus.PAID, com.freshbulk.enums.PaymentStatus.PARTIALLY_REFUNDED, com.freshbulk.enums.PaymentStatus.REFUNDED)
              AND p.capturedAt >= :fromTs AND p.capturedAt <= :toTs
            """)
    BigDecimal sumCapturedOnlineBetween(@Param("fromTs") Instant fromTs, @Param("toTs") Instant toTs);
}
