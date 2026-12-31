package com.freshbulk.dto.inventory;

import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryMovementDto {

    private Long id;
    private Long productId;
    private String productName;
    private String productSku;
    private Long batchId;
    private String batchNumber;
    private InventoryMovementType movementType;
    private BigDecimal quantity;
    private ProductUnit unit;
    private BigDecimal stockBefore;
    private BigDecimal stockAfter;
    private String referenceType;
    private Long referenceId;
    private String reason;
    private String remarks;
    private String performedByName;
    private Instant createdAt;
}
