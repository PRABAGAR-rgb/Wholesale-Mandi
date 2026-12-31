package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.service.BusinessSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exposes strictly non-sensitive public business metadata and maintenance status.
 */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicInfoController {

    private final BusinessSettingsService settingsService;

    @GetMapping("/maintenance-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> maintenanceStatus() {
        var s = settingsService.getOrInitializeSettings();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("maintenanceMode", s.isMaintenanceMode());
        out.put("maintenanceMessage", s.getMaintenanceMessage() != null ? s.getMaintenanceMessage() : "");
        out.put("maintenanceEstimatedEnd", s.getMaintenanceEstimatedEnd() != null ? s.getMaintenanceEstimatedEnd() : "");
        return ResponseEntity.ok(ApiResponse.ok(out));
    }

    @GetMapping("/business-info")
    public ResponseEntity<ApiResponse<Map<String, Object>>> businessInfo() {
        var s = settingsService.getOrInitializeSettings();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("businessName", s.getBusinessName());
        out.put("businessAddress", s.getBusinessAddress() != null ? s.getBusinessAddress() : "");
        out.put("businessPhone", s.getBusinessPhone() != null ? s.getBusinessPhone() : "");
        out.put("supportEmail", s.getSupportEmail() != null ? s.getSupportEmail() : "");
        out.put("whatsappNumber", s.getWhatsappNumber() != null ? s.getWhatsappNumber() : "");
        out.put("operatingHours", s.getOperatingHours());
        out.put("weeklyHolidays", s.getWeeklyHolidays());
        out.put("currency", s.getCurrency());
        out.put("timezone", s.getTimezone());
        out.put("minWholesaleOrderAmount", s.getMinWholesaleOrderAmount());
        out.put("cancellationPolicySummary", s.getCancellationPolicySummary() != null ? s.getCancellationPolicySummary() : "");
        out.put("refundPolicySummary", s.getRefundPolicySummary() != null ? s.getRefundPolicySummary() : "");
        return ResponseEntity.ok(ApiResponse.ok(out));
    }
}
