package com.freshbulk.repository;

import com.freshbulk.entity.CodSettlementAllocation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CodSettlementAllocationRepository extends JpaRepository<CodSettlementAllocation, Long> {
    @EntityGraph(attributePaths = {"codCollection", "codCollection.order"})
    List<CodSettlementAllocation> findBySettlementId(Long settlementId);

    @EntityGraph(attributePaths = {"settlement", "settlement.verifiedBy", "codCollection", "codCollection.delivery", "codCollection.order"})
    List<CodSettlementAllocation> findByCodCollectionDeliveryPartnerId(Long deliveryPartnerId);
}
