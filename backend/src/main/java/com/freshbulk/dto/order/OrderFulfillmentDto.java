package com.freshbulk.dto.order;

import com.freshbulk.enums.FulfillmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderFulfillmentDto {
    private Long id;
    private Long orderId;
    private String orderNumber;
    private Long supplierId;
    private String supplierName;
    private String fulfillmentNumber;
    private FulfillmentStatus fulfillmentStatus;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private String supplierNotes;
    private String customerName;
    private String customerPhone;
    private String deliveryAddressSnapshot;
    private LocalDate scheduledDeliveryDate;
    private String scheduledSlotLabel;
    private Instant placedAt;
    private Instant confirmedAt;
    private Instant packedAt;
    private Instant dispatchedAt;
    private Instant deliveredAt;
    private Instant cancelledAt;
    private List<OrderItemDto> items;
}
