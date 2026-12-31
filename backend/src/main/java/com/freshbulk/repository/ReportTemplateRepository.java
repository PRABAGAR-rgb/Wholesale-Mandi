package com.freshbulk.repository;

import com.freshbulk.entity.ReportTemplate;
import com.freshbulk.enums.ReportType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, Long> {
    Optional<ReportTemplate> findByReportType(ReportType reportType);
    List<ReportTemplate> findByActiveTrueOrderByDisplayNameAsc();
}
