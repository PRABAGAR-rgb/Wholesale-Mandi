package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsDailyInventory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalyticsDailyInventoryRepository extends JpaRepository<AnalyticsDailyInventory, Long> {
    Optional<AnalyticsDailyInventory> findByMetricDate(LocalDate metricDate);
    List<AnalyticsDailyInventory> findByMetricDateBetweenOrderByMetricDateAsc(LocalDate start, LocalDate end);
}
