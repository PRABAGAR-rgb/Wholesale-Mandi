package com.freshbulk.dto.erp;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class BusinessSettingsDto {
    private Long id;
    private String businessName;
    private String businessAddress;
    private String businessPhone;
    private String supportEmail;
    private String currency;
    private String timezone;
    private String operatingHours;
    private String weeklyHolidays;
    private boolean purchaseApprovalRequired;
    private boolean expenseApprovalRequired;
    private boolean separateExpenseApprover;
    private boolean wastageApprovalRequired;
    private int quotationValidityDays;
    private int returnWindowHours;
    private int creditReminderDaysBefore;
    private int overdueReminderIntervalDays;
    private String reportPreferencesJson;
    private String gstin;
    private String whatsappNumber;
    private String invoicePrefix;
    private String orderPrefix;
    private java.math.BigDecimal minWholesaleOrderAmount;
    private java.math.BigDecimal defaultMoq;
    private String cancellationPolicySummary;
    private String refundPolicySummary;
    private boolean maintenanceMode;
    private String maintenanceMessage;
    private String maintenanceEstimatedEnd;
    private int dataRetentionDays;
    private Instant updatedAt;
}
