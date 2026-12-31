package com.freshbulk.dto.inventory;

import com.freshbulk.enums.WastageReason;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class WastageRecordRequest {

    @NotNull(message = "Batch ID is required")
    private Long batchId;

    @NotNull(message = "Wasted quantity is required")
    @DecimalMin(value = "0.001", message = "Wasted quantity must be positive")
    private BigDecimal wastedQuantity;

    @NotNull(message = "Wastage reason is required")
    private WastageReason reason;

    @Size(max = 500)
    private String description;

    private LocalDate wastageDate;
}
