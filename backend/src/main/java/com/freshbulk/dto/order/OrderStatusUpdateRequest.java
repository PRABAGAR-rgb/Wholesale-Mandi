package com.freshbulk.dto.order;

import com.freshbulk.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OrderStatusUpdateRequest {

    @NotNull(message = "Target status is required")
    private OrderStatus targetStatus;

    @Size(max = 500)
    private String remarks;

    @Size(max = 500)
    private String customerVisibleMessage;

    private boolean internalNote = false;
}
