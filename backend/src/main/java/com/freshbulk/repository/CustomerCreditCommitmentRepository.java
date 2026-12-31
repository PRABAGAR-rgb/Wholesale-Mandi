package com.freshbulk.repository;

import com.freshbulk.entity.CustomerCreditCommitment;
import com.freshbulk.enums.CreditCommitmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface CustomerCreditCommitmentRepository extends JpaRepository<CustomerCreditCommitment, Long> {

    Optional<CustomerCreditCommitment> findByOrderId(Long orderId);

    @Query("""
            SELECT COALESCE(SUM(c.committedAmount), 0)
            FROM CustomerCreditCommitment c
            WHERE c.creditAccount.customer.id = :customerId
              AND c.status = :status
            """)
    BigDecimal sumCommittedByCustomerAndStatus(
            @Param("customerId") Long customerId,
            @Param("status") CreditCommitmentStatus status
    );
}
