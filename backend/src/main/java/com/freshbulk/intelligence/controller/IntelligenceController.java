package com.freshbulk.intelligence.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.intelligence.dto.IntelligenceDtos;
import com.freshbulk.intelligence.service.InventoryRiskService;
import com.freshbulk.intelligence.service.SmartAlertService;
import com.freshbulk.intelligence.service.SmartReplenishmentService;
import com.freshbulk.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/intelligence")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
@RequiredArgsConstructor
public class IntelligenceController {

    private final SmartReplenishmentService replenishmentService;
    private final InventoryRiskService inventoryRiskService;
    private final SmartAlertService smartAlertService;

    @GetMapping("/replenishment")
    @PreAuthorize("hasAuthority('PERM_VIEW_INVENTORY_ANALYTICS') or hasAuthority('PERM_APPROVE_REPLENISHMENT') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.ReplenishmentItemDto>>> getReplenishment() {
        return ResponseEntity.ok(ApiResponse.ok(replenishmentService.getRecommendations()));
    }

    @PostMapping("/replenishment/generate")
    @PreAuthorize("hasAuthority('PERM_APPROVE_REPLENISHMENT') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.ReplenishmentItemDto>>> generateReplenishment() {
        return ResponseEntity.ok(ApiResponse.ok("Replenishment analysis completed",
                replenishmentService.generateRecommendations()));
    }

    @PostMapping("/replenishment/{id}/approve")
    @PreAuthorize("hasAuthority('PERM_APPROVE_REPLENISHMENT') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<IntelligenceDtos.ReplenishmentItemDto>> approveReplenishment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) IntelligenceDtos.ApproveReplenishmentRequest req,
            HttpServletRequest httpRequest
    ) {
        Long actorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Replenishment recommendation approved",
                replenishmentService.approveAndOptionallyDraftPo(
                        id,
                        req != null ? req : new IntelligenceDtos.ApproveReplenishmentRequest(),
                        actorId,
                        httpRequest
                )));
    }

    @PostMapping("/replenishment/{id}/reject")
    @PreAuthorize("hasAuthority('PERM_APPROVE_REPLENISHMENT') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<IntelligenceDtos.ReplenishmentItemDto>> rejectReplenishment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) IntelligenceDtos.RejectReplenishmentRequest req
    ) {
        Long actorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.ok("Replenishment recommendation rejected",
                replenishmentService.reject(id, req, actorId)));
    }

    @GetMapping("/inventory-risk")
    @PreAuthorize("hasAuthority('PERM_VIEW_INVENTORY_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.InventoryRiskItemDto>>> getInventoryRisk() {
        return ResponseEntity.ok(ApiResponse.ok(inventoryRiskService.getLatestRisks()));
    }

    @PostMapping("/inventory-risk/scan")
    @PreAuthorize("hasAuthority('PERM_VIEW_INVENTORY_ANALYTICS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.InventoryRiskItemDto>>> scanInventoryRisk() {
        return ResponseEntity.ok(ApiResponse.ok("Inventory expiry risk scan completed",
                inventoryRiskService.assessBatchRisks()));
    }

    @GetMapping("/anomalies")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SMART_ALERTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.BusinessAnomalyDto>>> getAnomalies() {
        return ResponseEntity.ok(ApiResponse.ok(smartAlertService.getAnomalies()));
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SMART_ALERTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.SmartAlertDto>>> getAlerts(
            @RequestParam(required = false) AlertStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok(smartAlertService.getAlerts(status)));
    }

    @PostMapping("/alerts/scan")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SMART_ALERTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<IntelligenceDtos.SmartAlertDto>>> scanAlerts() {
        return ResponseEntity.ok(ApiResponse.ok("Business anomaly and alert scan completed",
                smartAlertService.scanAndGenerateAlerts()));
    }

    @PostMapping("/alerts/{id}/acknowledge")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SMART_ALERTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<IntelligenceDtos.SmartAlertDto>> acknowledgeAlert(
            @PathVariable Long id,
            @RequestBody(required = false) IntelligenceDtos.AlertActionRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(smartAlertService.updateAlertStatus(
                id, AlertStatus.ACKNOWLEDGED, req, SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/alerts/{id}/resolve")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SMART_ALERTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<IntelligenceDtos.SmartAlertDto>> resolveAlert(
            @PathVariable Long id,
            @RequestBody(required = false) IntelligenceDtos.AlertActionRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(smartAlertService.updateAlertStatus(
                id, AlertStatus.RESOLVED, req, SecurityUtils.getCurrentUserId())));
    }

    @PostMapping("/alerts/{id}/dismiss")
    @PreAuthorize("hasAuthority('PERM_MANAGE_SMART_ALERTS') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<IntelligenceDtos.SmartAlertDto>> dismissAlert(
            @PathVariable Long id,
            @RequestBody(required = false) IntelligenceDtos.AlertActionRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(smartAlertService.updateAlertStatus(
                id, AlertStatus.DISMISSED, req, SecurityUtils.getCurrentUserId())));
    }
}
