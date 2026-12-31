package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsDailyFinancials;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalyticsDailyFinancialsRepository extends JpaRepository<AnalyticsDailyFinancials, Long> {
    Optional<AnalyticsDailyFinancials> findByMetricDate(LocalDate metricDate);
    List<AnalyticsDailyFinancials> findByMetricDateBetweenOrderByMetricDateAsc(LocalDate start, LocalDate end);
}
