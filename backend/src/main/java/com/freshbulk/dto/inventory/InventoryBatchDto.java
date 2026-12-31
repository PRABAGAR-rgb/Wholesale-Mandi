package com.freshbulk.dto.inventory;

import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.FreshnessLevel;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.QualityGrade;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryBatchDto {

    private Long id;
    private Long productId;
    private String productName;
    private String productSku;
    private Long supplierId;
    private String supplierName;
    private String batchNumber;
    private ProductUnit unitOfMeasure;
    private BigDecimal receivedQuantity;
    private BigDecimal availableQuantity;
    private BigDecimal reservedQuantity;
    private BigDecimal sellableQuantity;
    private BigDecimal damagedQuantity;
    private BigDecimal purchasePrice;
    private LocalDate harvestDate;
    private LocalDate receivedDate;
    private LocalDate expiryDate;
    private QualityGrade qualityGrade;
    private FreshnessLevel freshnessLevel;
    private String storageLocation;
    private BatchStatus batchStatus;
    private String inspectionNotes;
    private Instant createdAt;
    private Instant updatedAt;
}
