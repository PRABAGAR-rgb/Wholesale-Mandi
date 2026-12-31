package com.freshbulk.dto.phase8;

import com.freshbulk.enums.DocumentType;
import com.freshbulk.enums.InvoiceStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.TaxClassification;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class TaxAndInvoiceDtos {

    private TaxAndInvoiceDtos() {}

    @Data
    public static class TaxConfigurationUpdateRequest {
        private Boolean gstRegistered;
        @Size(max = 200)
        private String legalBusinessName;
        @Size(max = 200)
        private String tradeName;
        @Size(max = 20)
        private String gstin;
        @Size(max = 500)
        private String registeredAddress;
        @Size(max = 100)
        private String stateName;
        @Size(max = 10)
        private String stateCode;
        @Size(max = 100)
        private String defaultPlaceOfSupply;
        private Boolean pricesTaxInclusive;
        @DecimalMin("0.00")
        @DecimalMax("100.00")
        private BigDecimal deliveryChargeTaxRate;
        @Size(max = 20)
        private String deliveryChargeSacCode;
        @Size(max = 16)
        private String invoicePrefix;
        @Size(max = 16)
        private String financialYearCode;
        @Size(max = 1000)
        private String defaultDocumentTerms;
    }

    @Data
    @Builder
    public static class TaxConfigurationDto {
        private Long id;
        private boolean gstRegistered;
        private String legalBusinessName;
        private String tradeName;
        private String gstin;
        private String registeredAddress;
        private String stateName;
        private String stateCode;
        private String defaultPlaceOfSupply;
        private boolean pricesTaxInclusive;
        private BigDecimal deliveryChargeTaxRate;
        private String deliveryChargeSacCode;
        private String invoicePrefix;
        private String financialYearCode;
        private String defaultDocumentTerms;
        private Instant updatedAt;
    }

    @Data
    public static class ProductTaxRateRequest {
        @NotNull
        private Long productId;
        @Size(max = 20)
        private String hsnCode;
        @NotNull
        private TaxClassification taxClassification;
        @NotNull
        @DecimalMin("0.00")
        @DecimalMax("100.00")
        private BigDecimal gstRate;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
    }

    @Data
    @Builder
    public static class ProductTaxRateDto {
        private Long id;
        private Long productId;
        private String productName;
        private String sku;
        private String hsnCode;
        private TaxClassification taxClassification;
        private BigDecimal gstRate;
        private BigDecimal cgstRate;
        private BigDecimal sgstRate;
        private BigDecimal igstRate;
        private BigDecimal utgstRate;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private boolean active;
    }

    @Data
    @Builder
    public static class LineTaxBreakdown {
        private Long productId;
        private String hsnCode;
        private TaxClassification classification;
        private BigDecimal gstRate;
        private BigDecimal taxableValue;
        private BigDecimal cgstAmount;
        private BigDecimal sgstAmount;
        private BigDecimal igstAmount;
        private BigDecimal utgstAmount;
        private BigDecimal totalTax;
        private BigDecimal lineTotal;
    }

    @Data
    @Builder
    public static class InvoiceItemDto {
        private Long id;
        private String productName;
        private String hsnCode;
        private TaxClassification taxClassification;
        private BigDecimal quantity;
        private ProductUnit unit;
        private BigDecimal unitPrice;
        private BigDecimal discountAmount;
        private BigDecimal taxableValue;
        private BigDecimal gstRate;
        private BigDecimal cgstAmount;
        private BigDecimal sgstAmount;
        private BigDecimal igstAmount;
        private BigDecimal utgstAmount;
        private BigDecimal lineTotal;
    }

    @Data
    @Builder
    public static class InvoiceDto {
        private Long id;
        private String invoiceNumber;
        private DocumentType documentType;
        private String financialYear;
        private LocalDate invoiceDate;
        private InvoiceStatus invoiceStatus;
        private Long orderId;
        private String orderNumber;
        private Long customerId;
        private String customerName;
        private String customerBusinessName;
        private String placeOfSupply;
        private String businessName;
        private String businessAddress;
        private String businessPhone;
        private String businessEmail;
        private String businessGstin;
        private String customerGstin;
        private String billingAddress;
        private String deliveryAddress;
        private BigDecimal subtotal;
        private BigDecimal discountAmount;
        private BigDecimal taxableAmount;
        private BigDecimal cgstAmount;
        private BigDecimal sgstAmount;
        private BigDecimal igstAmount;
        private BigDecimal utgstAmount;
        private BigDecimal taxAmount;
        private BigDecimal deliveryCharge;
        private BigDecimal totalAmount;
        private String paymentMethod;
        private String paymentStatus;
        private String termsAndDeclarations;
        private Instant emailedAt;
        private Instant createdAt;
        private List<InvoiceItemDto> items;
    }

    @Data
    public static class CreateCreditNoteRequest {
        private Long customerReturnId;
        private Long refundId;
        @DecimalMin("0.01")
        private BigDecimal amount;
        @NotBlank
        @Size(max = 500)
        private String reason;
    }

    @Data
    @Builder
    public static class CreditNoteDto {
        private Long id;
        private String creditNoteNumber;
        private Long invoiceId;
        private String invoiceNumber;
        private Long orderId;
        private String orderNumber;
        private Long customerId;
        private String customerName;
        private LocalDate issueDate;
        private BigDecimal taxableAmount;
        private BigDecimal cgstAmount;
        private BigDecimal sgstAmount;
        private BigDecimal igstAmount;
        private BigDecimal totalAmount;
        private String reason;
        private String status;
        private Instant createdAt;
    }
}
