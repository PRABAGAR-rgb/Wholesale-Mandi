package com.freshbulk.repository;

import com.freshbulk.entity.CustomerReturn;
import com.freshbulk.enums.CustomerReturnStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CustomerReturnRepository extends JpaRepository<CustomerReturn, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT cr FROM CustomerReturn cr WHERE cr.id = :id")
    Optional<CustomerReturn> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"order", "customer", "inspectedBy", "approvedBy"})
    @Query("SELECT cr FROM CustomerReturn cr WHERE cr.id = :id")
    Optional<CustomerReturn> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"order", "customer"})
    @Query("""
            SELECT cr FROM CustomerReturn cr
            WHERE (:customerId IS NULL OR cr.customer.id = :customerId)
              AND (:status IS NULL OR cr.status = :status)
              AND (:search IS NULL OR LOWER(cr.returnNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(cr.order.orderNumber) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY cr.createdAt DESC
            """)
    Page<CustomerReturn> searchCustomerReturns(
            @Param("customerId") Long customerId,
            @Param("status") CustomerReturnStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    List<CustomerReturn> findByOrderId(Long orderId);

    long countByStatusIn(Collection<CustomerReturnStatus> statuses);
}
