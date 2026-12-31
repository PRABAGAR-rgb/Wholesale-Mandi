package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsDailySales;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalyticsDailySalesRepository extends JpaRepository<AnalyticsDailySales, Long> {
    Optional<AnalyticsDailySales> findByMetricDate(LocalDate metricDate);
    List<AnalyticsDailySales> findByMetricDateBetweenOrderByMetricDateAsc(LocalDate start, LocalDate end);
}
