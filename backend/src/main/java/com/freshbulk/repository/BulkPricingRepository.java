package com.freshbulk.repository;

import com.freshbulk.entity.BulkPricing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface BulkPricingRepository extends JpaRepository<BulkPricing, Long> {

    List<BulkPricing> findByProductIdAndIsActiveTrueOrderByMinimumQuantityAsc(Long productId);

    @Query("""
            SELECT bp FROM BulkPricing bp
            WHERE bp.product.id = :productId
              AND bp.isActive = true
              AND bp.effectiveFrom <= :asOf
              AND (bp.effectiveUntil IS NULL OR bp.effectiveUntil > :asOf)
            ORDER BY bp.minimumQuantity ASC
            """)
    List<BulkPricing> findCurrentActiveTiers(
            @Param("productId") Long productId,
            @Param("asOf") Instant asOf
    );

    @Query("""
            SELECT bp FROM BulkPricing bp
            WHERE bp.product.id IN :productIds
              AND bp.isActive = true
              AND bp.effectiveFrom <= :asOf
              AND (bp.effectiveUntil IS NULL OR bp.effectiveUntil > :asOf)
            ORDER BY bp.minimumQuantity ASC
            """)
    List<BulkPricing> findCurrentActiveTiersForProducts(
            @Param("productIds") List<Long> productIds,
            @Param("asOf") Instant asOf
    );

    /**
     * Retrieves active pricing tiers applicable to a given quantity at a specific UTC instant,
     * ordered from highest minimum_quantity first so the most specific slab is first.
     */
    @Query("""
            SELECT bp FROM BulkPricing bp
            WHERE bp.product.id = :productId
              AND bp.isActive = true
              AND bp.effectiveFrom <= :asOf
              AND (bp.effectiveUntil IS NULL OR bp.effectiveUntil > :asOf)
              AND bp.minimumQuantity <= :quantity
              AND (bp.maximumQuantity IS NULL OR bp.maximumQuantity >= :quantity)
            ORDER BY bp.minimumQuantity DESC
            """)
    List<BulkPricing> findApplicableTiers(
            @Param("productId") Long productId,
            @Param("quantity") BigDecimal quantity,
            @Param("asOf") Instant asOf
    );

    /**
     * Checks whether any active pricing tier overlaps a candidate quantity and effective date window.
     */
    @Query("""
            SELECT bp FROM BulkPricing bp
            WHERE bp.product.id = :productId
              AND bp.isActive = true
              AND (:excludeId IS NULL OR bp.id <> :excludeId)
              AND bp.minimumQuantity <= COALESCE(:maxQty, bp.minimumQuantity)
              AND (bp.maximumQuantity IS NULL OR bp.maximumQuantity >= :minQty)
              AND bp.effectiveFrom < COALESCE(:effectiveUntil, bp.effectiveFrom)
              AND (bp.effectiveUntil IS NULL OR bp.effectiveUntil > :effectiveFrom)
            """)
    List<BulkPricing> findOverlappingTiers(
            @Param("productId") Long productId,
            @Param("minQty") BigDecimal minQty,
            @Param("maxQty") BigDecimal maxQty,
            @Param("effectiveFrom") Instant effectiveFrom,
            @Param("effectiveUntil") Instant effectiveUntil,
            @Param("excludeId") Long excludeId
    );

    List<BulkPricing> findByProductIdOrderByMinimumQuantityAsc(Long productId);

    void deleteByProductId(Long productId);
}
