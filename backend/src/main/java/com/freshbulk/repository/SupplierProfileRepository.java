package com.freshbulk.repository;

import com.freshbulk.entity.SupplierProfile;
import com.freshbulk.enums.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SupplierProfileRepository extends JpaRepository<SupplierProfile, Long> {

    Optional<SupplierProfile> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user"})
    Page<SupplierProfile> findByVerificationStatus(VerificationStatus verificationStatus, Pageable pageable);

    long countByVerificationStatus(VerificationStatus verificationStatus);

    @EntityGraph(attributePaths = {"user"})
    @Query("""
            SELECT s FROM SupplierProfile s
            WHERE (:status IS NULL OR s.verificationStatus = :status)
              AND (:search IS NULL OR LOWER(s.supplierName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(s.farmName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(s.user.email) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY s.supplierName ASC
            """)
    Page<SupplierProfile> searchSuppliers(
            @Param("status") VerificationStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
