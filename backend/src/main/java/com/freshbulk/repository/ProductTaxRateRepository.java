package com.freshbulk.repository;

import com.freshbulk.entity.ProductTaxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ProductTaxRateRepository extends JpaRepository<ProductTaxRate, Long> {
    @Query("""
            SELECT ptr FROM ProductTaxRate ptr
            WHERE ptr.product.id = :productId
              AND ptr.active = true
              AND ptr.effectiveFrom <= :onDate
              AND (ptr.effectiveTo IS NULL OR ptr.effectiveTo >= :onDate)
            ORDER BY ptr.effectiveFrom DESC, ptr.id DESC
            """)
    List<ProductTaxRate> findActiveRatesForProduct(
            @Param("productId") Long productId,
            @Param("onDate") LocalDate onDate
    );

    default Optional<ProductTaxRate> findEffectiveRate(Long productId, LocalDate onDate) {
        List<ProductTaxRate> list = findActiveRatesForProduct(productId, onDate);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    List<ProductTaxRate> findByProductIdOrderByEffectiveFromDesc(Long productId);
}
