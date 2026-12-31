package com.freshbulk.dto.order;

import com.freshbulk.enums.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatusHistoryDto {
    private Long id;
    private OrderStatus previousStatus;
    private OrderStatus newStatus;
    private Long changedById;
    private String changedByName;
    private String actorRole;
    private String reason;
    private String customerVisibleMessage;
    private String remarks;
    private boolean internal;
    private Instant createdAt;
}
