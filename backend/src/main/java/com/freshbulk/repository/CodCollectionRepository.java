package com.freshbulk.repository;

import com.freshbulk.entity.CodCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CodCollectionRepository extends JpaRepository<CodCollection, Long> {
    Optional<CodCollection> findByDeliveryId(Long deliveryId);
    boolean existsByDeliveryId(Long deliveryId);

    @EntityGraph(attributePaths = {"order", "delivery", "deliveryPartner", "deliveryPartner.user"})
    Page<CodCollection> findByDeliveryPartnerIdOrderByCollectedAtDesc(Long deliveryPartnerId, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "delivery"})
    List<CodCollection> findByDeliveryPartnerIdOrderByCollectedAtDesc(Long deliveryPartnerId);

    @EntityGraph(attributePaths = {"order", "delivery", "deliveryPartner", "deliveryPartner.user"})
    @Query("""
            SELECT c FROM CodCollection c
            WHERE (:partnerId IS NULL OR c.deliveryPartner.id = :partnerId)
              AND NOT EXISTS (SELECT 1 FROM CodSettlementAllocation a WHERE a.codCollection.id = c.id)
            ORDER BY c.collectedAt ASC
            """)
    List<CodCollection> findUnsettledCollections(@Param("partnerId") Long partnerId);

    @Query("""
            SELECT COALESCE(SUM(c.collectedAmount), 0) FROM CodCollection c
            WHERE c.deliveryPartner.id = :partnerId
              AND NOT EXISTS (SELECT 1 FROM CodSettlementAllocation a WHERE a.codCollection.id = c.id)
            """)
    BigDecimal sumUnsettledAmountByPartner(@Param("partnerId") Long partnerId);
}
