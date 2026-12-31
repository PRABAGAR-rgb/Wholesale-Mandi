package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsDeliveryMetrics;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AnalyticsDeliveryMetricsRepository extends JpaRepository<AnalyticsDeliveryMetrics, Long> {
    Optional<AnalyticsDeliveryMetrics> findByDeliveryPartnerIdAndMetricDate(Long deliveryPartnerId, LocalDate metricDate);
    List<AnalyticsDeliveryMetrics> findByMetricDateBetweenOrderByMetricDateAsc(LocalDate start, LocalDate end);
}
