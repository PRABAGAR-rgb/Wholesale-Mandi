package com.freshbulk.repository;

import com.freshbulk.entity.ReportExecutionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportExecutionHistoryRepository extends JpaRepository<ReportExecutionHistory, Long> {
    Optional<ReportExecutionHistory> findByIdempotencyKey(String idempotencyKey);
    List<ReportExecutionHistory> findTop50ByOrderByExecutedAtDesc();
}
