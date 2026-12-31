package com.freshbulk.dto.inventory;

import com.freshbulk.enums.InventoryMovementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StockAdjustmentRequest {

    @NotNull(message = "Batch ID is required")
    private Long batchId;

    @NotNull(message = "Adjustment type is required")
    private InventoryMovementType adjustmentType;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.001", message = "Adjustment quantity must be positive")
    private BigDecimal quantity;

    @NotBlank(message = "Reason is required for every stock adjustment")
    @Size(max = 255)
    private String reason;

    @Size(max = 500)
    private String remarks;
}
