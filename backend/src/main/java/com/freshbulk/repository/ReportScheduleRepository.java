package com.freshbulk.repository;

import com.freshbulk.entity.ReportSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ReportScheduleRepository extends JpaRepository<ReportSchedule, Long> {
    List<ReportSchedule> findByEnabledTrueOrderByNextRunAtAsc();
    List<ReportSchedule> findByEnabledTrueAndNextRunAtLessThanEqual(Instant now);
    List<ReportSchedule> findAllByOrderByCreatedAtDesc();
}
