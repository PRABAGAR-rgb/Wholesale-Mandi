package com.freshbulk.repository;

import com.freshbulk.entity.AnalyticsJobHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnalyticsJobHistoryRepository extends JpaRepository<AnalyticsJobHistory, Long> {
    Optional<AnalyticsJobHistory> findByRunKey(String runKey);
    List<AnalyticsJobHistory> findTop50ByOrderByStartedAtDesc();
}
