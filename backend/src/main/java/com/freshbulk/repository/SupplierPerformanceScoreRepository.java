package com.freshbulk.repository;

import com.freshbulk.entity.SupplierPerformanceScore;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SupplierPerformanceScoreRepository extends JpaRepository<SupplierPerformanceScore, Long> {
    Optional<SupplierPerformanceScore> findBySupplierIdAndPeriodStartAndPeriodEnd(
            Long supplierId, LocalDate periodStart, LocalDate periodEnd);
    List<SupplierPerformanceScore> findTop50ByOrderByPeriodEndDescWeightedOverallScoreDesc();
    List<SupplierPerformanceScore> findBySupplierIdOrderByPeriodEndDesc(Long supplierId);
}
