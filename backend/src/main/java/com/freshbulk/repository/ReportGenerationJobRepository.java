package com.freshbulk.repository;

import com.freshbulk.entity.ReportGenerationJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportGenerationJobRepository extends JpaRepository<ReportGenerationJob, Long> {
    Optional<ReportGenerationJob> findByJobCode(String jobCode);
    List<ReportGenerationJob> findTop50ByOrderByCreatedAtDesc();
}
