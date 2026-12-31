package com.freshbulk.repository;

import com.freshbulk.entity.CustomerCreditAccount;
import com.freshbulk.enums.CreditStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerCreditAccountRepository extends JpaRepository<CustomerCreditAccount, Long> {

    Optional<CustomerCreditAccount> findByCustomerId(Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CustomerCreditAccount c WHERE c.customer.id = :customerId")
    Optional<CustomerCreditAccount> findByCustomerIdForUpdate(@Param("customerId") Long customerId);

    @EntityGraph(attributePaths = {"customer", "approvedBy"})
    @Query("""
            SELECT c FROM CustomerCreditAccount c
            WHERE (:status IS NULL OR c.creditStatus = :status)
              AND (:search IS NULL OR LOWER(c.customer.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.customer.email) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY c.updatedAt DESC
            """)
    Page<CustomerCreditAccount> searchCreditAccounts(
            @Param("status") CreditStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
