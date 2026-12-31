package com.freshbulk.repository;

import com.freshbulk.entity.PriceHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface PriceHistoryRepository extends JpaRepository<PriceHistory, Long> {

    List<PriceHistory> findByProductIdOrderByEffectiveAtDesc(Long productId);

    List<PriceHistory> findByProductIdAndEffectiveAtGreaterThanEqualOrderByEffectiveAtAsc(
            Long productId,
            Instant since
    );

    @Query("""
            SELECT ph FROM PriceHistory ph
            WHERE ph.product.id IN :productIds
              AND ph.effectiveAt = (
                SELECT MAX(ph2.effectiveAt) FROM PriceHistory ph2 WHERE ph2.product.id = ph.product.id
              )
            """)
    List<PriceHistory> findLatestForProducts(@Param("productIds") List<Long> productIds);

    Page<PriceHistory> findByProductIdOrderByEffectiveAtDesc(Long productId, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "changedBy"})
    @Query("""
            SELECT ph FROM PriceHistory ph
            WHERE (:supplierId IS NULL OR ph.product.supplier.id = :supplierId)
              AND (:productId IS NULL OR ph.product.id = :productId)
              AND (:fromInstant IS NULL OR ph.effectiveAt >= :fromInstant)
              AND (:toInstant IS NULL OR ph.effectiveAt <= :toInstant)
            ORDER BY ph.effectiveAt DESC, ph.id DESC
            """)
    Page<PriceHistory> searchHistory(
            @Param("supplierId") Long supplierId,
            @Param("productId") Long productId,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable
    );
}
