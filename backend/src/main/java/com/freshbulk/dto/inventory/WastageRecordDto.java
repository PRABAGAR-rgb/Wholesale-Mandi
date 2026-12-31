package com.freshbulk.dto.inventory;

import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.WastageApprovalStatus;
import com.freshbulk.enums.WastageReason;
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
public class WastageRecordDto {

    private Long id;
    private Long productId;
    private String productName;
    private String productSku;
    private Long batchId;
    private String batchNumber;
    private Long supplierId;
    private String supplierName;
    private BigDecimal wastedQuantity;
    private ProductUnit unit;
    private WastageReason reason;
    private String description;
    private LocalDate wastageDate;
    private BigDecimal estimatedCostImpact;
    private WastageApprovalStatus approvalStatus;
    private BigDecimal unitCost;
    private String approvedByName;
    private Instant approvedAt;
    private String approvalNotes;
    private String recordedByName;
    private Instant createdAt;
}
