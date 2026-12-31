package com.freshbulk.service;

import com.freshbulk.dto.erp.BusinessSettingsDto;
import com.freshbulk.dto.erp.BusinessSettingsUpdateRequest;
import com.freshbulk.entity.BusinessSettings;
import com.freshbulk.entity.User;
import com.freshbulk.repository.BusinessSettingsRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.ZoneId;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BusinessSettingsService {

    private final BusinessSettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final ErpAuditService erpAuditService;

    @Transactional
    public BusinessSettings getOrInitializeSettings() {
        return settingsRepository.findTopByOrderByIdAsc().orElseGet(() -> {
            BusinessSettings defaults = new BusinessSettings();
            return settingsRepository.save(defaults);
        });
    }

    @Transactional
    public BusinessSettingsDto getSettingsDto() {
        return toDto(getOrInitializeSettings());
    }

    @Transactional
    public BusinessSettingsDto updateSettings(BusinessSettingsUpdateRequest req, Long actorId, HttpServletRequest request) {
        BusinessSettings settings = getOrInitializeSettings();
        Map<String, Object> prev = Map.of(
                "businessName", settings.getBusinessName(),
                "timezone", settings.getTimezone(),
                "quotationValidityDays", settings.getQuotationValidityDays(),
                "returnWindowHours", settings.getReturnWindowHours(),
                "separateExpenseApprover", settings.isSeparateExpenseApprover()
        );

        if (StringUtils.hasText(req.getBusinessName())) settings.setBusinessName(req.getBusinessName().trim());
        if (req.getBusinessAddress() != null) settings.setBusinessAddress(req.getBusinessAddress().trim());
        if (req.getBusinessPhone() != null) settings.setBusinessPhone(req.getBusinessPhone().trim());
        if (req.getSupportEmail() != null) settings.setSupportEmail(req.getSupportEmail().trim());
        if (StringUtils.hasText(req.getCurrency())) settings.setCurrency(req.getCurrency().trim().toUpperCase());
        if (StringUtils.hasText(req.getTimezone())) {
            ZoneId.of(req.getTimezone().trim()); // validate timezone
            settings.setTimezone(req.getTimezone().trim());
        }
        if (req.getOperatingHours() != null) settings.setOperatingHours(req.getOperatingHours().trim());
        if (req.getWeeklyHolidays() != null) settings.setWeeklyHolidays(req.getWeeklyHolidays().trim());
        if (req.getPurchaseApprovalRequired() != null) settings.setPurchaseApprovalRequired(req.getPurchaseApprovalRequired());
        if (req.getExpenseApprovalRequired() != null) settings.setExpenseApprovalRequired(req.getExpenseApprovalRequired());
        if (req.getSeparateExpenseApprover() != null) settings.setSeparateExpenseApprover(req.getSeparateExpenseApprover());
        if (req.getWastageApprovalRequired() != null) settings.setWastageApprovalRequired(req.getWastageApprovalRequired());
        if (req.getQuotationValidityDays() != null) settings.setQuotationValidityDays(req.getQuotationValidityDays());
        if (req.getReturnWindowHours() != null) settings.setReturnWindowHours(req.getReturnWindowHours());
        if (req.getCreditReminderDaysBefore() != null) settings.setCreditReminderDaysBefore(req.getCreditReminderDaysBefore());
        if (req.getOverdueReminderIntervalDays() != null) settings.setOverdueReminderIntervalDays(req.getOverdueReminderIntervalDays());
        if (req.getReportPreferencesJson() != null) settings.setReportPreferencesJson(req.getReportPreferencesJson());
        if (req.getGstin() != null) settings.setGstin(req.getGstin().trim());
        if (req.getWhatsappNumber() != null) settings.setWhatsappNumber(req.getWhatsappNumber().trim());
        if (StringUtils.hasText(req.getInvoicePrefix())) settings.setInvoicePrefix(req.getInvoicePrefix().trim().toUpperCase());
        if (StringUtils.hasText(req.getOrderPrefix())) settings.setOrderPrefix(req.getOrderPrefix().trim().toUpperCase());
        if (req.getMinWholesaleOrderAmount() != null) settings.setMinWholesaleOrderAmount(req.getMinWholesaleOrderAmount());
        if (req.getDefaultMoq() != null) settings.setDefaultMoq(req.getDefaultMoq());
        if (req.getCancellationPolicySummary() != null) settings.setCancellationPolicySummary(req.getCancellationPolicySummary().trim());
        if (req.getRefundPolicySummary() != null) settings.setRefundPolicySummary(req.getRefundPolicySummary().trim());
        if (req.getMaintenanceMode() != null) settings.setMaintenanceMode(req.getMaintenanceMode());
        if (req.getMaintenanceMessage() != null) settings.setMaintenanceMessage(req.getMaintenanceMessage().trim());
        if (req.getMaintenanceEstimatedEnd() != null) settings.setMaintenanceEstimatedEnd(req.getMaintenanceEstimatedEnd().trim());
        if (req.getDataRetentionDays() != null) settings.setDataRetentionDays(req.getDataRetentionDays());

        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        settings.setUpdatedBy(actor);
        settings = settingsRepository.save(settings);

        erpAuditService.record(
                actorId,
                "SUPER_ADMIN",
                "BUSINESS_SETTINGS_CHANGED",
                "BUSINESS_SETTINGS",
                settings.getId(),
                prev,
                Map.of(
                        "businessName", settings.getBusinessName(),
                        "timezone", settings.getTimezone(),
                        "quotationValidityDays", settings.getQuotationValidityDays(),
                        "returnWindowHours", settings.getReturnWindowHours(),
                        "separateExpenseApprover", settings.isSeparateExpenseApprover()
                ),
                "Platform business configuration updated",
                request
        );

        return toDto(settings);
    }

    public ZoneId getConfiguredZone() {
        return ZoneId.of(getOrInitializeSettings().getTimezone());
    }

    private BusinessSettingsDto toDto(BusinessSettings s) {
        return BusinessSettingsDto.builder()
                .id(s.getId())
                .businessName(s.getBusinessName())
                .businessAddress(s.getBusinessAddress())
                .businessPhone(s.getBusinessPhone())
                .supportEmail(s.getSupportEmail())
                .currency(s.getCurrency())
                .timezone(s.getTimezone())
                .operatingHours(s.getOperatingHours())
                .weeklyHolidays(s.getWeeklyHolidays())
                .purchaseApprovalRequired(s.isPurchaseApprovalRequired())
                .expenseApprovalRequired(s.isExpenseApprovalRequired())
                .separateExpenseApprover(s.isSeparateExpenseApprover())
                .wastageApprovalRequired(s.isWastageApprovalRequired())
                .quotationValidityDays(s.getQuotationValidityDays())
                .returnWindowHours(s.getReturnWindowHours())
                .creditReminderDaysBefore(s.getCreditReminderDaysBefore())
                .overdueReminderIntervalDays(s.getOverdueReminderIntervalDays())
                .reportPreferencesJson(s.getReportPreferencesJson())
                .gstin(s.getGstin())
                .whatsappNumber(s.getWhatsappNumber())
                .invoicePrefix(s.getInvoicePrefix())
                .orderPrefix(s.getOrderPrefix())
                .minWholesaleOrderAmount(s.getMinWholesaleOrderAmount())
                .defaultMoq(s.getDefaultMoq())
                .cancellationPolicySummary(s.getCancellationPolicySummary())
                .refundPolicySummary(s.getRefundPolicySummary())
                .maintenanceMode(s.isMaintenanceMode())
                .maintenanceMessage(s.getMaintenanceMessage())
                .maintenanceEstimatedEnd(s.getMaintenanceEstimatedEnd())
                .dataRetentionDays(s.getDataRetentionDays())
                .updatedAt(s.getUpdatedAt())
                .build();
    }
}
