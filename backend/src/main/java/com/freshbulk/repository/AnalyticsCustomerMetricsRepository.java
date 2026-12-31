package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsCustomerMetrics;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalyticsCustomerMetricsRepository extends JpaRepository<AnalyticsCustomerMetrics, Long> {
    Optional<AnalyticsCustomerMetrics> findByCustomerIdAndSnapshotDate(Long customerId, LocalDate snapshotDate);
    List<AnalyticsCustomerMetrics> findBySnapshotDateOrderByTotalSpendDesc(LocalDate snapshotDate);
}
