package com.freshbulk.reporting.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.reporting.dto.ReportDtos;
import com.freshbulk.reporting.service.ReportGenerationService;
import com.freshbulk.reporting.service.ReportScheduler;
import com.freshbulk.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
@RequiredArgsConstructor
public class ReportCenterController {

    private final ReportGenerationService generationService;
    private final ReportScheduler reportScheduler;

    @GetMapping("/templates")
    @PreAuthorize("hasAuthority('PERM_GENERATE_REPORTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ReportDtos.ReportTemplateDto>>> getTemplates() {
        return ResponseEntity.ok(ApiResponse.ok(generationService.listTemplates()));
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAuthority('PERM_GENERATE_REPORTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<byte[]> generateAndDownload(
            @Valid @RequestBody ReportDtos.ReportGenerateRequest req
    ) {
        Long actorId = SecurityUtils.getCurrentUserId();
        var file = generationService.generateReportFile(
                req.getReportType(), req.getReportFormat(), req.getFromDate(), req.getToDate(), actorId, true);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.filename() + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('PERM_GENERATE_REPORTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ReportDtos.ReportJobDto>>> getJobs() {
        return ResponseEntity.ok(ApiResponse.ok(generationService.getRecentJobs()));
    }

    @GetMapping("/jobs/{id}/download")
    @PreAuthorize("hasAuthority('PERM_GENERATE_REPORTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<byte[]> downloadJob(@PathVariable Long id) {
        var file = generationService.redownloadByJobId(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.filename() + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }

    @GetMapping("/schedules")
    @PreAuthorize("hasAuthority('PERM_MANAGE_REPORT_SCHEDULES') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ReportDtos.ReportScheduleDto>>> getSchedules() {
        return ResponseEntity.ok(ApiResponse.ok(reportScheduler.listSchedules()));
    }

    @PostMapping("/schedules")
    @PreAuthorize("hasAuthority('PERM_MANAGE_REPORT_SCHEDULES') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReportDtos.ReportScheduleDto>> createSchedule(
            @Valid @RequestBody ReportDtos.ReportScheduleRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Report schedule created",
                reportScheduler.createSchedule(req, SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/schedules/{id}/toggle")
    @PreAuthorize("hasAuthority('PERM_MANAGE_REPORT_SCHEDULES') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReportDtos.ReportScheduleDto>> toggleSchedule(
            @PathVariable Long id,
            @RequestParam boolean enabled
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reportScheduler.toggleSchedule(id, enabled)));
    }

    @PostMapping("/schedules/{id}/run-now")
    @PreAuthorize("hasAuthority('PERM_MANAGE_REPORT_SCHEDULES') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReportDtos.ReportExecutionHistoryDto>> runScheduleNow(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Scheduled report execution completed",
                reportScheduler.executeScheduleNow(id)));
    }

    @GetMapping("/executions")
    @PreAuthorize("hasAuthority('PERM_MANAGE_REPORT_SCHEDULES') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ReportDtos.ReportExecutionHistoryDto>>> getExecutions() {
        return ResponseEntity.ok(ApiResponse.ok(reportScheduler.listExecutionHistory()));
    }
}
