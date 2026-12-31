package com.freshbulk.dto.erp;

import com.freshbulk.enums.CreditStatus;
import com.freshbulk.enums.CustomerLedgerEntryType;
import com.freshbulk.enums.CustomerSegment;
import com.freshbulk.enums.ExpenseApprovalStatus;
import com.freshbulk.enums.ManualPaymentMethod;
import com.freshbulk.enums.PaymentPartyType;
import com.freshbulk.enums.PaymentVerificationStatus;
import com.freshbulk.enums.SupplierLedgerEntryType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class FinanceDtos {

    private FinanceDtos() {}

    @Data
    public static class CreditApproveRequest {
        @NotNull
        private Boolean creditEnabled;
        @NotNull
        private CreditStatus creditStatus;
        @NotNull
        @DecimalMin("0.00")
        private BigDecimal creditLimit;
        @Min(0)
        private int creditPeriodDays;
        @Min(0)
        private int maxOverdueGraceDays;
        private boolean blockOnOverdue = true;
        @Size(max = 1000)
        private String internalNotes;
    }

    @Data
    public static class CustomerSegmentUpdateRequest {
        @NotNull
        private CustomerSegment customerSegment;
    }

    @Data
    @Builder
    public static class CreditAccountDto {
        private Long id;
        private Long customerId;
        private String customerName;
        private String customerEmail;
        private String businessName;
        private boolean creditEnabled;
        private CreditStatus creditStatus;
        private BigDecimal creditLimit;
        private int creditPeriodDays;
        private int maxOverdueGraceDays;
        private boolean blockOnOverdue;
        private BigDecimal outstandingReceivables;
        private BigDecimal pendingCreditCommitments;
        private BigDecimal availableCredit;
        private BigDecimal overdueBalance;
        private String approvedByName;
        private Instant approvedAt;
        private String internalNotes;
    }

    @Data
    public static class CustomerLedgerAdjustmentRequest {
        @NotNull
        private CustomerLedgerEntryType entryType;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal amount;
        private LocalDate transactionDate;
        private LocalDate dueDate;
        @NotBlank
        @Size(max = 500)
        private String description;
    }

    @Data
    public static class SupplierLedgerAdjustmentRequest {
        @NotNull
        private SupplierLedgerEntryType entryType;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal amount;
        private LocalDate transactionDate;
        private LocalDate dueDate;
        @Size(max = 100)
        private String supplierInvoiceReference;
        @NotBlank
        @Size(max = 500)
        private String notes;
    }

    @Data
    @Builder
    public static class CustomerLedgerEntryDto {
        private Long id;
        private String entryReference;
        private Long customerId;
        private String customerName;
        private LocalDate transactionDate;
        private CustomerLedgerEntryType entryType;
        private BigDecimal debitAmount;
        private BigDecimal creditAmount;
        private String currency;
        private LocalDate dueDate;
        private Long orderId;
        private String orderNumber;
        private Long businessPaymentId;
        private String paymentReference;
        private Long reversedEntryId;
        private String description;
        private String createdByName;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class CustomerLedgerSummaryDto {
        private Long customerId;
        private String customerName;
        private String businessName;
        private BigDecimal totalDebits;
        private BigDecimal totalCredits;
        private BigDecimal outstandingBalance;
        private CreditAccountDto creditAccount;
        private List<CustomerLedgerEntryDto> entries;
    }

    @Data
    @Builder
    public static class SupplierLedgerEntryDto {
        private Long id;
        private String entryReference;
        private Long supplierId;
        private String supplierName;
        private Long purchaseOrderId;
        private String poNumber;
        private Long goodsReceiptId;
        private String grnNumber;
        private String supplierInvoiceReference;
        private LocalDate transactionDate;
        private SupplierLedgerEntryType entryType;
        private BigDecimal payableAmount;
        private BigDecimal paymentAmount;
        private BigDecimal adjustmentAmount;
        private LocalDate dueDate;
        private Long businessPaymentId;
        private Long reversedEntryId;
        private String notes;
        private String createdByName;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class SupplierLedgerSummaryDto {
        private Long supplierId;
        private String supplierName;
        private BigDecimal totalPayables;
        private BigDecimal totalPayments;
        private BigDecimal totalAdjustments;
        private BigDecimal outstandingPayable;
        private List<SupplierLedgerEntryDto> entries;
    }

    @Data
    public static class PaymentAllocationInput {
        private Long orderId;
        private Long purchaseOrderId;
        private Long goodsReceiptId;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal allocatedAmount;
    }

    @Data
    public static class RecordPaymentRequest {
        @NotNull
        private PaymentPartyType partyType;
        private Long customerId;
        private Long supplierId;
        @NotNull
        private ManualPaymentMethod paymentMethod;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal amount;
        private LocalDate paymentDate;
        @Size(max = 120)
        private String externalReference;
        @Size(max = 1000)
        private String notes;
        private boolean confirmImmediately;
        @Valid
        private List<PaymentAllocationInput> allocations;
    }

    @Data
    public static class ReverseReasonRequest {
        @NotBlank
        @Size(max = 500)
        private String reason;
    }

    @Data
    @Builder
    public static class PaymentAllocationDto {
        private Long id;
        private Long orderId;
        private String orderNumber;
        private Long purchaseOrderId;
        private String poNumber;
        private Long goodsReceiptId;
        private String grnNumber;
        private BigDecimal allocatedAmount;
    }

    @Data
    @Builder
    public static class BusinessPaymentDto {
        private Long id;
        private String paymentReference;
        private PaymentPartyType partyType;
        private Long customerId;
        private String customerName;
        private Long supplierId;
        private String supplierName;
        private ManualPaymentMethod paymentMethod;
        private BigDecimal amount;
        private BigDecimal allocatedAmount;
        private LocalDate paymentDate;
        private String externalReference;
        private PaymentVerificationStatus verificationStatus;
        private String notes;
        private String recordedByName;
        private String verifiedByName;
        private Instant verifiedAt;
        private String reversalReason;
        private Instant createdAt;
        private List<PaymentAllocationDto> allocations;
    }

    @Data
    @Builder
    public static class ExpenseCategoryDto {
        private Long id;
        private String name;
        private String code;
        private String description;
        private boolean active;
    }

    @Data
    public static class ExpenseCategoryRequest {
        @NotBlank
        @Size(max = 100)
        private String name;
        @NotBlank
        @Size(max = 40)
        private String code;
        @Size(max = 300)
        private String description;
        private Boolean active = true;
    }

    @Data
    public static class CreateExpenseRequest {
        @NotNull
        private Long categoryId;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal amount;
        private LocalDate expenseDate;
        @NotBlank
        @Size(max = 30)
        private String paymentMethod;
        @NotBlank
        @Size(max = 1000)
        private String description;
        private Long relatedOrderId;
        private Long relatedPurchaseOrderId;
        @Size(max = 500)
        private String receiptUrl;
        private boolean submitForApproval;
    }

    @Data
    @Builder
    public static class BusinessExpenseDto {
        private Long id;
        private String expenseReference;
        private Long categoryId;
        private String categoryName;
        private BigDecimal amount;
        private LocalDate expenseDate;
        private String paymentMethod;
        private String description;
        private Long relatedOrderId;
        private Long relatedPurchaseOrderId;
        private String receiptUrl;
        private ExpenseApprovalStatus approvalStatus;
        private String rejectionReason;
        private String reversalReason;
        private String createdByName;
        private String approvedByName;
        private Instant approvedAt;
        private Instant createdAt;
    }
}
