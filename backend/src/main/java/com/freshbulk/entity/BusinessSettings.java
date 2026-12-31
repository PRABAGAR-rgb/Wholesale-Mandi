package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "business_settings")
public class BusinessSettings extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 200)
    @Column(name = "business_name", nullable = false, length = 200)
    private String businessName = "Arun Wholesale Mandi";

    @Size(max = 500)
    @Column(name = "business_address", length = 500)
    private String businessAddress;

    @Size(max = 30)
    @Column(name = "business_phone", length = 30)
    private String businessPhone;

    @Size(max = 255)
    @Column(name = "support_email", length = 255)
    private String supportEmail;

    @NotBlank
    @Size(min = 3, max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "INR";

    @NotBlank
    @Size(max = 60)
    @Column(name = "timezone", nullable = false, length = 60)
    private String timezone = "Asia/Kolkata";

    @Size(max = 200)
    @Column(name = "operating_hours", length = 200)
    private String operatingHours = "04:00 AM - 08:00 PM";

    @Size(max = 120)
    @Column(name = "weekly_holidays", length = 120)
    private String weeklyHolidays = "Sunday";

    @Column(name = "purchase_approval_required", nullable = false)
    private boolean purchaseApprovalRequired = true;

    @Column(name = "expense_approval_required", nullable = false)
    private boolean expenseApprovalRequired = true;

    @Column(name = "separate_expense_approver", nullable = false)
    private boolean separateExpenseApprover = true;

    @Column(name = "wastage_approval_required", nullable = false)
    private boolean wastageApprovalRequired = false;

    @Min(1)
    @Column(name = "quotation_validity_days", nullable = false)
    private int quotationValidityDays = 7;

    @Min(1)
    @Column(name = "return_window_hours", nullable = false)
    private int returnWindowHours = 48;

    @Min(0)
    @Column(name = "credit_reminder_days_before", nullable = false)
    private int creditReminderDaysBefore = 3;

    @Min(1)
    @Column(name = "overdue_reminder_interval_days", nullable = false)
    private int overdueReminderIntervalDays = 3;

    @Column(name = "report_preferences_json", columnDefinition = "TEXT")
    private String reportPreferencesJson;

    @Size(max = 20)
    @Column(name = "gstin", length = 20)
    private String gstin;

    @Size(max = 30)
    @Column(name = "whatsapp_number", length = 30)
    private String whatsappNumber;

    @Size(max = 20)
    @Column(name = "invoice_prefix", nullable = false, length = 20)
    private String invoicePrefix = "AWM";

    @Size(max = 20)
    @Column(name = "order_prefix", nullable = false, length = 20)
    private String orderPrefix = "ORD";

    @Column(name = "min_wholesale_order_amount", nullable = false, precision = 15, scale = 2)
    private java.math.BigDecimal minWholesaleOrderAmount = java.math.BigDecimal.ZERO.setScale(2);

    @Column(name = "default_moq", nullable = false, precision = 15, scale = 3)
    private java.math.BigDecimal defaultMoq = new java.math.BigDecimal("5.000");

    @Size(max = 1000)
    @Column(name = "cancellation_policy_summary", length = 1000)
    private String cancellationPolicySummary;

    @Size(max = 1000)
    @Column(name = "refund_policy_summary", length = 1000)
    private String refundPolicySummary;

    @Column(name = "maintenance_mode", nullable = false)
    private boolean maintenanceMode = false;

    @Size(max = 500)
    @Column(name = "maintenance_message", length = 500)
    private String maintenanceMessage;

    @Size(max = 120)
    @Column(name = "maintenance_estimated_end", length = 120)
    private String maintenanceEstimatedEnd;

    @Min(30)
    @Column(name = "data_retention_days", nullable = false)
    private int dataRetentionDays = 2555;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", foreignKey = @ForeignKey(name = "fk_business_settings_updated_by"))
    private User updatedBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
