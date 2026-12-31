package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.erp.BusinessSettingsUpdateRequest;
import com.freshbulk.enums.AuthSessionStatus;
import com.freshbulk.enums.EmailStatus;
import com.freshbulk.repository.*;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.BusinessSettingsService;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Super Admin read-only system observability & controlled maintenance-mode endpoints.
 * Reports actual runtime JVM, Hikari pool, storage, queue, and session metrics — never fabricated values.
 */
@RestController
@RequestMapping("/api/v1/super-admin/system")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class SystemAdminController {

    private final BusinessSettingsService settingsService;
    private final AuthSessionRepository authSessionRepository;
    private final EmailOutboxRepository emailOutboxRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final AnalyticsJobHistoryRepository analyticsJobRepository;
    private final ObjectProvider<DataSource> dataSourceProvider;

    @Value("${app.version:1.0.0}")
    private String appVersion;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    @Data
    public static class MaintenanceToggleRequest {
        private boolean enabled;
        private String message;
        private String estimatedEnd;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSystemOverview() {
        Runtime rt = Runtime.getRuntime();
        long maxMb = rt.maxMemory() / (1024 * 1024);
        long totalMb = rt.totalMemory() / (1024 * 1024);
        long freeMb = rt.freeMemory() / (1024 * 1024);
        long usedMb = totalMb - freeMb;

        File rootDir = new File(".");
        long freeDiskGb = rootDir.getFreeSpace() / (1024L * 1024L * 1024L);
        long totalDiskGb = rootDir.getTotalSpace() / (1024L * 1024L * 1024L);

        Map<String, Object> dbPool = new LinkedHashMap<>();
        DataSource ds = dataSourceProvider.getIfAvailable();
        if (ds instanceof HikariDataSource hikari && hikari.getHikariPoolMXBean() != null) {
            dbPool.put("activeConnections", hikari.getHikariPoolMXBean().getActiveConnections());
            dbPool.put("idleConnections", hikari.getHikariPoolMXBean().getIdleConnections());
            dbPool.put("totalConnections", hikari.getHikariPoolMXBean().getTotalConnections());
            dbPool.put("threadsAwaitingConnection", hikari.getHikariPoolMXBean().getThreadsAwaitingConnection());
        } else {
            dbPool.put("status", "Available (non-MXBean pool)");
        }

        long activeSessions = authSessionRepository.findAll().stream()
                .filter(s -> s.getStatus() == AuthSessionStatus.ACTIVE)
                .count();
        long pendingEmails = emailOutboxRepository.findAll().stream()
                .filter(e -> e.getStatus() == EmailStatus.PENDING || e.getStatus() == EmailStatus.FAILED)
                .count();

        var settings = settingsService.getOrInitializeSettings();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("applicationVersion", appVersion);
        out.put("activeProfile", activeProfile);
        out.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000L);
        out.put("jvmMemoryUsedMb", usedMb);
        out.put("jvmMemoryMaxMb", maxMb);
        out.put("availableProcessors", rt.availableProcessors());
        out.put("diskFreeGb", freeDiskGb);
        out.put("diskTotalGb", totalDiskGb);
        out.put("hikariPool", dbPool);
        out.put("activeAuthSessions", activeSessions);
        out.put("pendingOrFailedEmails", pendingEmails);
        out.put("totalWebhookEventsRecorded", webhookEventRepository.count());
        out.put("recentAnalyticsJobsCount", analyticsJobRepository.count());
        out.put("maintenanceMode", settings.isMaintenanceMode());
        out.put("maintenanceMessage", settings.getMaintenanceMessage());
        out.put("maintenanceEstimatedEnd", settings.getMaintenanceEstimatedEnd());
        out.put("serverTimeUtc", Instant.now().toString());
        return ResponseEntity.ok(ApiResponse.ok(out));
    }

    @PostMapping("/maintenance")
    public ResponseEntity<ApiResponse<Object>> toggleMaintenance(
            @RequestBody MaintenanceToggleRequest req,
            HttpServletRequest httpRequest
    ) {
        BusinessSettingsUpdateRequest upd = new BusinessSettingsUpdateRequest();
        upd.setMaintenanceMode(req.isEnabled());
        upd.setMaintenanceMessage(req.getMessage());
        upd.setMaintenanceEstimatedEnd(req.getEstimatedEnd());
        return ResponseEntity.ok(ApiResponse.ok("Maintenance mode updated",
                settingsService.updateSettings(upd, SecurityUtils.getCurrentUserId(), httpRequest)));
    }
}
