package com.freshbulk.dto.erp;

import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QuotationStatus;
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

public final class QuotationDtos {

    private QuotationDtos() {}

    @Data
    public static class QuotationItemInput {
        @NotNull
        private Long productId;
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal requestedQuantity;
        private ProductUnit unit;
        @DecimalMin("0.00")
        private BigDecimal targetUnitPrice;
        @Size(max = 500)
        private String notes;
    }

    @Data
    public static class CreateQuotationRequest {
        private LocalDate preferredDeliveryDate;
        @Size(max = 1000)
        private String customerNotes;
        @NotEmpty
        @Valid
        private List<QuotationItemInput> items;
    }

    @Data
    public static class AdminQuotationItemPrice {
        @NotNull
        private Long quotationItemId;
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal offeredQuantity;
        @NotNull
        @DecimalMin("0.01")
        private BigDecimal offeredUnitPrice;
        @Size(max = 500)
        private String notes;
    }

    @Data
    public static class AdminQuotationRespondRequest {
        @DecimalMin("0.00")
        private BigDecimal discountAmount = BigDecimal.ZERO;
        private Instant validUntil;
        @Size(max = 1000)
        private String adminNotes;
        @NotEmpty
        @Valid
        private List<AdminQuotationItemPrice> items;
    }

    @Data
    public static class CustomerActionRequest {
        @Size(max = 500)
        private String reason;
        @Size(max = 1000)
        private String notes;
    }

    @Data
    public static class ConvertQuotationToOrderRequest {
        @NotNull
        private Long deliveryAddressId;
        private Long billingAddressId;
        private DeliveryMethod deliveryMethod = DeliveryMethod.STANDARD;
        private Long deliverySlotId;
        private LocalDate scheduledDeliveryDate;
        private PaymentMethod paymentMethod = PaymentMethod.CASH_ON_DELIVERY;
        @Size(max = 100)
        private String idempotencyKey;
        @Size(max = 500)
        private String deliveryInstructions;
    }

    @Data
    @Builder
    public static class QuotationItemDto {
        private Long id;
        private Long productId;
        private String productNameSnapshot;
        private ProductUnit unit;
        private BigDecimal requestedQuantity;
        private BigDecimal offeredQuantity;
        private BigDecimal targetUnitPrice;
        private BigDecimal offeredUnitPrice;
        private BigDecimal lineTotal;
        private String notes;
    }

    @Data
    @Builder
    public static class QuotationVersionDto {
        private Long id;
        private int versionNumber;
        private QuotationStatus statusSnapshot;
        private BigDecimal offeredSubtotal;
        private BigDecimal offeredDiscount;
        private BigDecimal offeredTotal;
        private Instant validUntil;
        private String notes;
        private String createdByName;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class QuotationDto {
        private Long id;
        private String quoteNumber;
        private Long customerId;
        private String customerName;
        private String customerEmail;
        private QuotationStatus status;
        private LocalDate preferredDeliveryDate;
        private String customerNotes;
        private String adminNotes;
        private String rejectionReason;
        private int currentVersion;
        private Instant validUntil;
        private BigDecimal subtotal;
        private BigDecimal discountAmount;
        private BigDecimal grandTotal;
        private Long convertedOrderId;
        private String convertedOrderNumber;
        private String reviewedByName;
        private Instant createdAt;
        private Instant updatedAt;
        private List<QuotationItemDto> items;
        private List<QuotationVersionDto> versions;
    }
}
