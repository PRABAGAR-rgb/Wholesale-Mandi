package com.freshbulk.dto.product;

import com.freshbulk.enums.FreshnessLevel;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
public class ProductSaveRequest {

    @NotBlank(message = "Product name is required")
    @Size(max = 180, message = "Product name must not exceed 180 characters")
    private String name;

    @NotNull(message = "Category is required")
    private Long categoryId;

    /**
     * Required when created by an Admin/Super Admin; ignored and derived from authenticated user for Suppliers.
     */
    private Long supplierId;

    @Size(max = 500)
    private String shortDescription;

    @Size(max = 5000)
    private String description;

    @NotNull(message = "Selling unit is required")
    private ProductUnit baseUnit;

    private ProductUnit inventoryUnit;

    @DecimalMin(value = "0.001", message = "Unit conversion factor must be positive")
    private BigDecimal unitConversionFactor = new BigDecimal("1.000");

    @NotNull(message = "Base selling price is required")
    @DecimalMin(value = "0.01", message = "Base selling price must be greater than zero")
    private BigDecimal basePrice;

    @DecimalMin(value = "0.00", message = "Tax rate cannot be negative")
    private BigDecimal taxRate = new BigDecimal("0.00");

    @Size(max = 20)
    private String hsnCode;

    @NotNull(message = "Minimum order quantity is required")
    @DecimalMin(value = "0.001", message = "Minimum order quantity must be positive")
    private BigDecimal minimumOrderQuantity;

    @NotNull(message = "Quantity increment is required")
    @DecimalMin(value = "0.001", message = "Quantity increment must be positive")
    private BigDecimal quantityIncrement;

    @DecimalMin(value = "0.000", message = "Low-stock threshold cannot be negative")
    private BigDecimal lowStockThreshold;

    @NotNull(message = "Quality grade is required")
    private QualityGrade qualityGrade;

    @Size(max = 150)
    private String originLocation;

    @Size(max = 500)
    private String storageInstructions;

    @Size(max = 150)
    private String seasonalAvailability;

    private Boolean organic = Boolean.FALSE;

    private Boolean featured = Boolean.FALSE;

    private Boolean submitForApproval = Boolean.FALSE;

    private Boolean publishImmediately = Boolean.FALSE;

    @Valid
    private List<BulkTierInput> bulkPricingTiers;

    @Valid
    private OpeningStockInput openingStock;

    @Data
    public static class BulkTierInput {
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal minimumQuantity;

        @DecimalMin("0.001")
        private BigDecimal maximumQuantity;

        @NotNull
        @DecimalMin("0.01")
        private BigDecimal pricePerUnit;

        private Instant effectiveFrom;
        private Instant effectiveUntil;
        private Boolean active = Boolean.TRUE;
    }

    @Data
    public static class OpeningStockInput {
        @NotNull
        @DecimalMin("0.001")
        private BigDecimal quantity;

        @NotNull
        @DecimalMin("0.00")
        private BigDecimal purchaseCostPerUnit;

        @Size(max = 80)
        private String batchNumber;

        private LocalDate harvestDate;
        private LocalDate receivedDate;
        private LocalDate expiryDate;
        private FreshnessLevel freshnessLevel = FreshnessLevel.FRESH;

        @Size(max = 150)
        private String storageLocation;

        @Size(max = 500)
        private String inspectionNotes;
    }
}
