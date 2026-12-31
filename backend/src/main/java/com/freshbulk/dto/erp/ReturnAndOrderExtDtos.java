package com.freshbulk.dto.erp;

import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.CreditStatus;
import com.freshbulk.enums.CustomerReturnStatus;
import com.freshbulk.enums.CustomerSegment;
import com.freshbulk.enums.OrderPriority;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.PurchaseReturnStatus;
import com.freshbulk.enums.ReturnItemDisposition;
import com.freshbulk.enums.ReturnReason;
import com.freshbulk.enums.VerificationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ReturnAndOrderExtDtos {

    private ReturnAndOrderExtDtos() {}

    @Data
    public static class AdminOrderExtUpdateRequest {
        private OrderPriority priority;
        private Instant fulfillmentDeadline;
        @Size(max = 1000)
        private String internalNotes;
        @Size(max = 500)
        private String customerNotes;
        private Boolean issueFlag;
        @Size(max = 500)
        private String issueSummary;
        @Size(max = 500)
        private String amendmentNotes;
    }

    @Data
    public static class BulkOrderActionRequest {
        @NotEmpty
        private List<Long> orderIds;
        @NotNull
        private OrderStatus targetStatus;
        @Size(max = 500)
        private String remarks;
    }

    @Data
    public static class CustomerReturnItemInput {
        @NotNull
        private Long orderItemId;
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal returnedQuantity;
    }

    @Data
    public static class CreateCustomerReturnRequest {
        @NotNull
        private Long orderId;
        @NotNull
        private ReturnReason reason;
        @Size(max = 1000)
        private String customerNotes;
        @Size(max = 500)
        private String supportingImageUrl;
        @NotEmpty
        @Valid
        private List<CustomerReturnItemInput> items;
    }

    @Data
    public static class InspectReturnItemInput {
        @NotNull
        private Long returnItemId;
        @NotNull
        private ReturnItemDisposition disposition;
        @Size(max = 500)
        private String inspectionNotes;
    }

    @Data
    public static class InspectCustomerReturnRequest {
        @Size(max = 1000)
        private String adminNotes;
        @NotEmpty
        @Valid
        private List<InspectReturnItemInput> items;
    }

    @Data
    @Builder
    public static class CustomerReturnItemDto {
        private Long id;
        private Long orderItemId;
        private Long productId;
        private String productName;
        private BigDecimal returnedQuantity;
        private ProductUnit unit;
        private BigDecimal unitPriceSnapshot;
        private BigDecimal lineCreditAmount;
        private ReturnItemDisposition disposition;
        private Long restoredBatchId;
        private String inspectionNotes;
    }

    @Data
    @Builder
    public static class CustomerReturnDto {
        private Long id;
        private String returnNumber;
        private Long orderId;
        private String orderNumber;
        private Long customerId;
        private String customerName;
        private CustomerReturnStatus status;
        private ReturnReason reason;
        private String customerNotes;
        private String adminNotes;
        private String rejectionReason;
        private String supportingImageUrl;
        private BigDecimal totalRefundCredit;
        private String approvedByName;
        private String inspectedByName;
        private Instant createdAt;
        private Instant updatedAt;
        private List<CustomerReturnItemDto> items;
    }

    @Data
    public static class PurchaseReturnItemInput {
        @NotNull
        private Long goodsReceiptItemId;
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal returnedQuantity;
        private boolean previouslyAccepted;
        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class CreatePurchaseReturnRequest {
        @NotNull
        private Long supplierId;
        @NotNull
        private Long purchaseOrderId;
        private Long goodsReceiptId;
        @NotBlank
        @Size(max = 500)
        private String reason;
        @Size(max = 1000)
        private String notes;
        @NotEmpty
        @Valid
        private List<PurchaseReturnItemInput> items;
    }

    @Data
    @Builder
    public static class PurchaseReturnItemDto {
        private Long id;
        private Long goodsReceiptItemId;
        private Long productId;
        private String productName;
        private BigDecimal returnedQuantity;
        private ProductUnit unit;
        private BigDecimal unitCostSnapshot;
        private BigDecimal lineCreditAmount;
        private boolean previouslyAccepted;
        private String reason;
    }

    @Data
    @Builder
    public static class PurchaseReturnDto {
        private Long id;
        private String returnNumber;
        private Long supplierId;
        private String supplierName;
        private Long purchaseOrderId;
        private String poNumber;
        private Long goodsReceiptId;
        private String grnNumber;
        private PurchaseReturnStatus status;
        private String reason;
        private String notes;
        private BigDecimal totalCreditAmount;
        private String createdByName;
        private String approvedByName;
        private Instant createdAt;
        private List<PurchaseReturnItemDto> items;
    }

    @Data
    @Builder
    public static class SupplierCrmSummaryDto {
        private Long supplierId;
        private Long userId;
        private String supplierName;
        private String farmName;
        private String email;
        private String phoneNumber;
        private String supplierCategory;
        private String internalNotes;
        private VerificationStatus verificationStatus;
        private long totalPurchaseOrders;
        private BigDecimal totalAcceptedPurchaseValue;
        private BigDecimal totalPaid;
        private BigDecimal outstandingPayable;
        private BigDecimal onTimeDeliveryPercentage;
        private BigDecimal rejectionPercentage;
    }

    @Data
    public static class UpdateSupplierCrmRequest {
        @Size(max = 60)
        private String supplierCategory;
        @Size(max = 1000)
        private String internalNotes;
    }

    @Data
    @Builder
    public static class CustomerCrmSummaryDto {
        private Long customerId;
        private Long profileId;
        private String fullName;
        private String profileImageUrl;
        private String businessName;
        private BusinessType businessType;
        private CustomerSegment customerSegment;
        private String email;
        private String phoneNumber;
        private boolean emailVerified;
        private String accountStatus;
        private long totalOrders;
        private long completedOrders;
        private long cancelledOrders;
        private BigDecimal totalRecognizedPurchases;
        private BigDecimal outstandingBalance;
        private CreditStatus creditStatus;
        private BigDecimal creditLimit;
        private Instant lastOrderAt;
    }
}
