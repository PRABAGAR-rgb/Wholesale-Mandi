package com.freshbulk.repository;

import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CustomerSegment;
import com.freshbulk.enums.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {

    Optional<CustomerProfile> findByUserId(Long userId);

    List<CustomerProfile> findByUserIdIn(Collection<Long> userIds);

    Page<CustomerProfile> findByVerificationStatus(VerificationStatus verificationStatus, Pageable pageable);

    long countByVerificationStatus(VerificationStatus verificationStatus);

    @EntityGraph(attributePaths = {"user"})
    @Query("""
            SELECT c FROM CustomerProfile c
            WHERE (:businessType IS NULL OR c.businessType = :businessType)
              AND (:segment IS NULL OR c.customerSegment = :segment)
              AND (:search IS NULL OR LOWER(c.businessName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.user.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.user.email) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY c.createdAt DESC
            """)
    Page<CustomerProfile> searchCustomers(
            @Param("businessType") BusinessType businessType,
            @Param("segment") CustomerSegment segment,
            @Param("search") String search,
            Pageable pageable
    );
}
