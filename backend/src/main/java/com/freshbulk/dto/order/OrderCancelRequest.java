package com.freshbulk.dto.order;

import com.freshbulk.enums.CancellationReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OrderCancelRequest {

    @NotNull(message = "Cancellation reason is required")
    private CancellationReason reason;

    @Size(max = 500)
    private String remarks;
}
