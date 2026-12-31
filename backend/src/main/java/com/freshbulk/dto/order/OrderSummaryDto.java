package com.freshbulk.dto.order;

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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderSummaryDto {
    private Long id;
    private String orderNumber;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private OrderStatus orderStatus;
    private PaymentStatus paymentStatus;
    private PaymentMethod paymentMethod;
    private DeliveryMethod deliveryMethod;
    private LocalDate scheduledDeliveryDate;
    private String scheduledSlotLabel;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal deliveryCharge;
    private BigDecimal totalAmount;
    private String currency;
    private int itemCount;
    private boolean cancellable;
    private OrderPriority priority;
    private Instant fulfillmentDeadline;
    private boolean issueFlag;
    private boolean delayed;
    private Instant placedAt;
    private Instant reservationExpiresAt;
}
