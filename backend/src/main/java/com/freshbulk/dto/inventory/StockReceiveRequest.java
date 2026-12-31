package com.freshbulk.dto.inventory;

import com.freshbulk.enums.FreshnessLevel;
import com.freshbulk.enums.QualityGrade;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StockReceiveRequest {

    @NotNull(message = "Product ID is required")
    private Long productId;

    @Size(max = 80, message = "Batch number must not exceed 80 characters")
    private String batchNumber;

    @NotNull(message = "Received quantity is required")
    @DecimalMin(value = "0.001", message = "Received quantity must be positive")
    private BigDecimal quantity;

    @NotNull(message = "Purchase cost per unit is required")
    @DecimalMin(value = "0.00", message = "Purchase cost cannot be negative")
    private BigDecimal purchaseCostPerUnit;

    private LocalDate harvestDate;

    private LocalDate receivedDate;

    private LocalDate expiryDate;

    private QualityGrade qualityGrade;

    private FreshnessLevel freshnessLevel = FreshnessLevel.FRESH;

    @Size(max = 150)
    private String storageLocation;

    @Size(max = 500)
    private String inspectionNotes;

    private boolean openingStock = false;
}
