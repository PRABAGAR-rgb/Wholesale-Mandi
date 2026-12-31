package com.freshbulk.reporting.service;

import com.freshbulk.entity.ReportGenerationJob;
import com.freshbulk.entity.ReportTemplate;
import com.freshbulk.enums.ReportFormat;
import com.freshbulk.enums.ReportType;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.reporting.dto.ReportDtos;
import com.freshbulk.repository.ReportGenerationJobRepository;
import com.freshbulk.repository.ReportTemplateRepository;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReportGenerationService {

    private final ReportTemplateRepository templateRepository;
    private final ReportGenerationJobRepository jobRepository;
    private final ReportDataAssemblerService assemblerService;
    private final CsvReportService csvReportService;
    private final ExcelReportService excelReportService;
    private final PdfReportService pdfReportService;
    private final BusinessSettingsService settingsService;

    public record GeneratedReportFile(String filename, String contentType, byte[] bytes, ReportGenerationJob job) {}

    @Transactional(readOnly = true)
    public List<ReportDtos.ReportTemplateDto> listTemplates() {
        return templateRepository.findByActiveTrueOrderByDisplayNameAsc().stream()
                .map(t -> ReportDtos.ReportTemplateDto.builder()
                        .id(t.getId())
                        .templateCode(t.getTemplateCode())
                        .reportType(t.getReportType().name())
                        .displayName(t.getDisplayName())
                        .description(t.getDescription())
                        .defaultFormat(t.getDefaultFormat().name())
                        .requiredPermission(t.getRequiredPermission())
                        .build())
                .toList();
    }

    @Transactional
    public GeneratedReportFile generateReportFile(
            ReportType reportType,
            ReportFormat format,
            LocalDate fromDate,
            LocalDate toDate,
            Long requestedBy,
            boolean enforceCallerPermission
    ) {
        LocalDate end = toDate != null ? toDate : LocalDate.now(settingsService.getConfiguredZone());
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        Instant started = Instant.now();

        ReportGenerationJob job = jobRepository.save(ReportGenerationJob.builder()
                .jobCode("RPT-" + end + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .reportType(reportType)
                .reportFormat(format)
                .fromDate(start)
                .toDate(end)
                .jobStatus("PROCESSING")
                .requestedBy(requestedBy)
                .startedAt(started)
                .build());

        try {
            var dataset = assemblerService.assemble(reportType, start, end, enforceCallerPermission);
            byte[] bytes;
            String ext;
            String contentType;
            switch (format) {
                case CSV -> {
                    bytes = csvReportService.exportToCsv(dataset.title(), dataset.headers(), dataset.rows(), dataset.disclaimer());
                    ext = "csv";
                    contentType = "text/csv";
                }
                case EXCEL -> {
                    bytes = excelReportService.exportToExcel(dataset.title(), dataset.subtitle(), dataset.headers(), dataset.rows(), dataset.disclaimer());
                    ext = "xlsx";
                    contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
                }
                default -> {
                    bytes = pdfReportService.exportToPdf(dataset.title(), dataset.subtitle(), dataset.headers(), dataset.rows(), dataset.disclaimer());
                    ext = "pdf";
                    contentType = "application/pdf";
                }
            }

            String filename = reportType.name().toLowerCase() + "-" + start + "-to-" + end + "." + ext;
            job.setJobStatus("COMPLETED");
            job.setFileName(filename);
            job.setFileSizeBytes((long) bytes.length);
            job.setRowCount(dataset.rows().size());
            job.setCompletedAt(Instant.now());
            job = jobRepository.save(job);
            return new GeneratedReportFile(filename, contentType, bytes, job);
        } catch (Exception ex) {
            job.setJobStatus("FAILED");
            job.setCompletedAt(Instant.now());
            job.setErrorMessage(ex.getMessage());
            jobRepository.save(job);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.ReportJobDto> getRecentJobs() {
        return jobRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(this::toJobDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public GeneratedReportFile redownloadByJobId(Long jobId) {
        ReportGenerationJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Report job not found: " + jobId));
        return generateReportFile(job.getReportType(), job.getReportFormat(), job.getFromDate(), job.getToDate(), job.getRequestedBy(), true);
    }

    public ReportDtos.ReportJobDto toJobDto(ReportGenerationJob j) {
        return ReportDtos.ReportJobDto.builder()
                .id(j.getId())
                .jobCode(j.getJobCode())
                .reportType(j.getReportType().name())
                .reportFormat(j.getReportFormat().name())
                .fromDate(j.getFromDate())
                .toDate(j.getToDate())
                .jobStatus(j.getJobStatus())
                .fileName(j.getFileName())
                .fileSizeBytes(j.getFileSizeBytes())
                .rowCount(j.getRowCount())
                .startedAt(j.getStartedAt())
                .completedAt(j.getCompletedAt())
                .errorMessage(j.getErrorMessage())
                .build();
    }
}
