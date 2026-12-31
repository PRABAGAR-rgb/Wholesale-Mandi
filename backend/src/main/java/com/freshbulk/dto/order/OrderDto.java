package com.freshbulk.dto.order;

import com.freshbulk.enums.CancellationReason;
import com.freshbulk.enums.DeliveryMethod;
import com.freshbulk.enums.OrderPriority;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentMethod;
import com.freshbulk.enums.PaymentStatus;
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
public class OrderDto {
    private Long id;
    private String orderNumber;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String customerBusinessName;
    private OrderStatus orderStatus;
    private PaymentStatus paymentStatus;
    private PaymentMethod paymentMethod;
    private DeliveryMethod deliveryMethod;
    private Long deliveryZoneId;
    private String deliveryZoneName;
    private Long deliverySlotId;
    private String scheduledSlotLabel;
    private LocalDate scheduledDeliveryDate;
    private String deliveryAddressSnapshot;
    private String billingAddressSnapshot;
    private String customerNotes;
    private String deliveryInstructions;
    private OrderPriority priority;
    private Instant fulfillmentDeadline;
    private String internalNotes;
    private boolean issueFlag;
    private String issueSummary;
    private String amendmentNotes;
    private Long sourceQuotationId;
    private BigDecimal cogsAmount;
    private BigDecimal baseSubtotal;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxableSubtotal;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal utgstAmount;
    private BigDecimal taxAmount;
    private String placeOfSupply;
    private BigDecimal totalWeightKg;
    private BigDecimal deliveryCharge;
    private BigDecimal totalAmount;
    private String currency;
    private CancellationReason cancellationReason;
    private String cancellationRemarks;
    private boolean cancellable;
    private Instant placedAt;
    private Instant confirmedAt;
    private Instant packedAt;
    private Instant dispatchedAt;
    private Instant deliveredAt;
    private Instant cancelledAt;
    private Instant expiredAt;
    private Instant reservationExpiresAt;
    private List<OrderItemDto> items;
    private List<OrderFulfillmentDto> fulfillments;
    private List<OrderStatusHistoryDto> timeline;
    private List<PaymentSummaryDto> payments;
}
