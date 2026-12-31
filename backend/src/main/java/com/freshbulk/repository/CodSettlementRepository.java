package com.freshbulk.repository;

import com.freshbulk.entity.CodSettlement;
import com.freshbulk.enums.CodSettlementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CodSettlementRepository extends JpaRepository<CodSettlement, Long> {
    @EntityGraph(attributePaths = {"deliveryPartner", "deliveryPartner.user", "verifiedBy"})
    Page<CodSettlement> findByDeliveryPartnerIdOrderByCreatedAtDesc(Long partnerId, Pageable pageable);

    @EntityGraph(attributePaths = {"deliveryPartner", "deliveryPartner.user", "verifiedBy"})
    List<CodSettlement> findByDeliveryPartnerIdOrderBySettlementDateDescCreatedAtDesc(Long partnerId);

    @EntityGraph(attributePaths = {"deliveryPartner", "deliveryPartner.user", "verifiedBy"})
    @Query("""
            SELECT s FROM CodSettlement s
            WHERE (:partnerId IS NULL OR s.deliveryPartner.id = :partnerId)
              AND (:status IS NULL OR s.status = :status)
            ORDER BY s.createdAt DESC
            """)
    Page<CodSettlement> searchSettlements(
            @Param("partnerId") Long partnerId,
            @Param("status") CodSettlementStatus status,
            Pageable pageable
    );
}
