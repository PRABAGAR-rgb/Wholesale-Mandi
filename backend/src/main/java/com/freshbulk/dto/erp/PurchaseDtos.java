package com.freshbulk.dto.erp;

import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.PurchaseStatus;
import com.freshbulk.enums.QualityGrade;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PurchaseDtos {

    private PurchaseDtos() {}

    @Data
    public static class PurchaseItemInput {
        @NotNull
        private Long productId;
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal orderedQuantity;
        private ProductUnit purchasingUnit;
        @NotNull
        @DecimalMin("0.00")
        private BigDecimal unitPurchasePrice;
        private QualityGrade qualityGrade;
        @DecimalMin("0.00")
        private BigDecimal taxAmount = BigDecimal.ZERO;
        private LocalDate expectedArrivalDate;
    }

    @Data
    public static class CreatePurchaseRequest {
        @NotNull
        private Long supplierId;
        private LocalDate purchaseDate;
        private LocalDate expectedDeliveryDate;
        @DecimalMin("0.00")
        private BigDecimal discountAmount = BigDecimal.ZERO;
        @DecimalMin("0.00")
        private BigDecimal transportationCharges = BigDecimal.ZERO;
        @DecimalMin("0.00")
        private BigDecimal loadingCharges = BigDecimal.ZERO;
        @DecimalMin("0.00")
        private BigDecimal unloadingCharges = BigDecimal.ZERO;
        @DecimalMin("0.00")
        private BigDecimal otherExpenses = BigDecimal.ZERO;
        @Size(max = 1000)
        private String notes;
        private boolean submitImmediately;
        @NotEmpty
        @Valid
        private List<PurchaseItemInput> items;
    }

    @Data
    public static class ApprovalActionRequest {
        @Size(max = 500)
        private String remarks;
        @Size(max = 500)
        private String reason;
        private boolean sendToSupplierImmediately;
    }

    @Data
    @Builder
    public static class PurchaseOrderItemDto {
        private Long id;
        private Long productId;
        private String productNameSnapshot;
        private BigDecimal orderedQuantity;
        private BigDecimal receivedQuantity;
        private BigDecimal acceptedQuantity;
        private BigDecimal rejectedQuantity;
        private BigDecimal damagedQuantity;
        private BigDecimal remainingReceivableQuantity;
        private ProductUnit purchasingUnit;
        private BigDecimal unitPurchasePrice;
        private QualityGrade qualityGrade;
        private BigDecimal taxAmount;
        private BigDecimal lineTotal;
        private LocalDate expectedArrivalDate;
    }

    @Data
    @Builder
    public static class PurchaseHistoryDto {
        private Long id;
        private PurchaseStatus previousStatus;
        private PurchaseStatus newStatus;
        private String action;
        private String actorName;
        private String remarks;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class PurchaseOrderDto {
        private Long id;
        private String poNumber;
        private Long supplierId;
        private String supplierName;
        private LocalDate purchaseDate;
        private LocalDate expectedDeliveryDate;
        private PurchaseStatus purchaseStatus;
        private PaymentStatus paymentStatus;
        private BigDecimal subtotal;
        private BigDecimal discountAmount;
        private BigDecimal transportationCharges;
        private BigDecimal loadingCharges;
        private BigDecimal unloadingCharges;
        private BigDecimal otherExpenses;
        private BigDecimal taxAmount;
        private BigDecimal grandTotal;
        private String notes;
        private String rejectionReason;
        private String createdByName;
        private String approvedByName;
        private Instant submittedAt;
        private Instant approvedAt;
        private Instant createdAt;
        private Instant updatedAt;
        private List<PurchaseOrderItemDto> items;
        private List<PurchaseHistoryDto> history;
    }

    @Data
    public static class GrnItemInput {
        @NotNull
        private Long purchaseOrderItemId;
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal receivedQuantity;
        @NotNull
        @DecimalMin("0.000")
        private BigDecimal acceptedQuantity;
        @DecimalMin("0.000")
        private BigDecimal rejectedQuantity = BigDecimal.ZERO;
        @DecimalMin("0.000")
        private BigDecimal damagedQuantity = BigDecimal.ZERO;
        private BigDecimal actualWeight;
        private QualityGrade qualityGrade;
        @Size(max = 80)
        private String batchNumber;
        private LocalDate harvestDate;
        private LocalDate expiryDate;
        @Size(max = 500)
        private String inspectionNotes;
    }

    @Data
    public static class CreateGrnRequest {
        @NotNull
        private Long purchaseOrderId;
        @Size(max = 100)
        private String idempotencyKey;
        private LocalDate receivedDate;
        @Size(max = 1000)
        private String inspectionNotes;
        @NotEmpty
        @Valid
        private List<GrnItemInput> items;
    }

    @Data
    @Builder
    public static class GoodsReceiptItemDto {
        private Long id;
        private Long purchaseOrderItemId;
        private Long productId;
        private String productName;
        private Long inventoryBatchId;
        private String batchNumber;
        private BigDecimal receivedQuantity;
        private BigDecimal acceptedQuantity;
        private BigDecimal rejectedQuantity;
        private BigDecimal damagedQuantity;
        private BigDecimal actualWeight;
        private QualityGrade qualityGrade;
        private LocalDate harvestDate;
        private LocalDate expiryDate;
        private BigDecimal unitPurchasePrice;
        private BigDecimal allocatedCost;
        private BigDecimal landedUnitCost;
        private BigDecimal lineTotalCost;
        private String inspectionNotes;
    }

    @Data
    @Builder
    public static class GoodsReceiptDto {
        private Long id;
        private String grnNumber;
        private Long purchaseOrderId;
        private String poNumber;
        private Long supplierId;
        private String supplierName;
        private LocalDate receivedDate;
        private BigDecimal totalReceivedQuantity;
        private BigDecimal totalAcceptedQuantity;
        private BigDecimal totalRejectedQuantity;
        private BigDecimal totalDamagedQuantity;
        private BigDecimal allocatedProcurementCost;
        private BigDecimal acceptedGoodsValue;
        private BigDecimal totalLandedCost;
        private String inspectionNotes;
        private String receivedByName;
        private Instant createdAt;
        private List<GoodsReceiptItemDto> items;
    }

    @Data
    @Builder
    public static class SupplierPerformanceDto {
        private Long supplierId;
        private String supplierName;
        private long totalPurchaseOrders;
        private long completedPurchaseOrders;
        private BigDecimal totalOrderedQuantity;
        private BigDecimal totalAcceptedQuantity;
        private BigDecimal totalRejectedQuantity;
        private BigDecimal onTimeDeliveryPercentage;
        private BigDecimal rejectionPercentage;
        private BigDecimal averageProcurementCost;
        private BigDecimal totalAcceptedPurchaseValue;
        private BigDecimal totalPaidAmount;
        private BigDecimal outstandingPayable;
    }

    @Data
    @Builder
    public static class PurchaseReportDto {
        private LocalDate fromDate;
        private LocalDate toDate;
        private long totalPurchaseOrders;
        private long approvedOrCompletedOrders;
        private BigDecimal totalOrderValue;
        private BigDecimal totalProcurementCharges;
        private BigDecimal totalAcceptedLandedValue;
        private List<SupplierPerformanceDto> supplierBreakdown;
    }
}
