package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsSupplierMetrics;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalyticsSupplierMetricsRepository extends JpaRepository<AnalyticsSupplierMetrics, Long> {
    Optional<AnalyticsSupplierMetrics> findBySupplierIdAndSnapshotDate(Long supplierId, LocalDate snapshotDate);
    List<AnalyticsSupplierMetrics> findBySnapshotDateOrderByTotalPurchaseSpendDesc(LocalDate snapshotDate);
}
