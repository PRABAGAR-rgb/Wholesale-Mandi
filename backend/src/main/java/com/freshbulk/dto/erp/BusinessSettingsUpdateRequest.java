package com.freshbulk.dto.erp;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BusinessSettingsUpdateRequest {
    @Size(max = 200)
    private String businessName;
    @Size(max = 500)
    private String businessAddress;
    @Size(max = 30)
    private String businessPhone;
    @Size(max = 255)
    private String supportEmail;
    @Size(min = 3, max = 3)
    private String currency;
    @Size(max = 60)
    private String timezone;
    @Size(max = 200)
    private String operatingHours;
    @Size(max = 120)
    private String weeklyHolidays;
    private Boolean purchaseApprovalRequired;
    private Boolean expenseApprovalRequired;
    private Boolean separateExpenseApprover;
    private Boolean wastageApprovalRequired;
    @Min(1)
    private Integer quotationValidityDays;
    @Min(1)
    private Integer returnWindowHours;
    @Min(0)
    private Integer creditReminderDaysBefore;
    @Min(1)
    private Integer overdueReminderIntervalDays;
    private String reportPreferencesJson;
    @Size(max = 20)
    private String gstin;
    @Size(max = 30)
    private String whatsappNumber;
    @Size(max = 20)
    private String invoicePrefix;
    @Size(max = 20)
    private String orderPrefix;
    private java.math.BigDecimal minWholesaleOrderAmount;
    private java.math.BigDecimal defaultMoq;
    @Size(max = 1000)
    private String cancellationPolicySummary;
    @Size(max = 1000)
    private String refundPolicySummary;
    private Boolean maintenanceMode;
    @Size(max = 500)
    private String maintenanceMessage;
    @Size(max = 120)
    private String maintenanceEstimatedEnd;
    @Min(30)
    private Integer dataRetentionDays;
}
