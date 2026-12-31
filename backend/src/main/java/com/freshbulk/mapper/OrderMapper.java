package com.freshbulk.mapper;

import com.freshbulk.dto.order.OrderDto;
import com.freshbulk.dto.order.OrderFulfillmentDto;
import com.freshbulk.dto.order.OrderItemDto;
import com.freshbulk.dto.order.OrderStatusHistoryDto;
import com.freshbulk.dto.order.OrderSummaryDto;
import com.freshbulk.dto.order.PaymentSummaryDto;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.InventoryReservation;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderFulfillment;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.OrderStatusHistory;
import com.freshbulk.entity.Payment;
import com.freshbulk.enums.OrderStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Component
public class OrderMapper {

    public static final Set<OrderStatus> CANCELLABLE_ORDER_STATUSES = EnumSet.of(
            OrderStatus.PLACED,
            OrderStatus.PENDING,
            OrderStatus.CONFIRMED,
            OrderStatus.PROCESSING,
            OrderStatus.PACKED,
            OrderStatus.READY_FOR_DISPATCH
    );

    public OrderSummaryDto toSummaryDto(Order order, int itemCount, Instant reservationExpiresAt) {
        boolean delayed = order.getFulfillmentDeadline() != null
                && order.getFulfillmentDeadline().isBefore(Instant.now())
                && order.getOrderStatus() != OrderStatus.DELIVERED
                && order.getOrderStatus() != OrderStatus.CANCELLED
                && order.getOrderStatus() != OrderStatus.REJECTED
                && order.getOrderStatus() != OrderStatus.EXPIRED;
        return OrderSummaryDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .customerId(order.getCustomer().getId())
                .customerName(order.getCustomer().getFullName())
                .customerEmail(order.getCustomer().getEmail())
                .orderStatus(order.getOrderStatus())
                .paymentStatus(order.getPaymentStatus())
                .paymentMethod(order.getPaymentMethod())
                .deliveryMethod(order.getDeliveryMethod())
                .scheduledDeliveryDate(order.getScheduledDeliveryDate())
                .scheduledSlotLabel(order.getScheduledSlotLabel())
                .subtotal(order.getSubtotal())
                .discountAmount(order.getDiscountAmount())
                .taxAmount(order.getTaxAmount())
                .deliveryCharge(order.getDeliveryCharge())
                .totalAmount(order.getTotalAmount())
                .currency(order.getCurrency())
                .itemCount(itemCount)
                .cancellable(CANCELLABLE_ORDER_STATUSES.contains(order.getOrderStatus()))
                .priority(order.getPriority())
                .fulfillmentDeadline(order.getFulfillmentDeadline())
                .issueFlag(order.isIssueFlag())
                .delayed(delayed)
                .placedAt(order.getPlacedAt())
                .reservationExpiresAt(reservationExpiresAt)
                .build();
    }

    public OrderDto toOrderDto(
            Order order,
            CustomerProfile customerProfile,
            InventoryReservation reservation,
            List<OrderItem> items,
            List<OrderFulfillment> fulfillments,
            List<OrderStatusHistory> history,
            List<Payment> payments,
            boolean includeInternalHistory
    ) {
        List<OrderItemDto> itemDtos = items.stream().map(this::toItemDto).toList();
        List<OrderFulfillmentDto> fulfillmentDtos = fulfillments.stream()
                .map(f -> toFulfillmentDto(
                        f,
                        itemDtos.stream().filter(i -> f.getId().equals(i.getFulfillmentId())).toList()
                ))
                .toList();

        List<OrderStatusHistoryDto> timeline = history.stream()
                .filter(h -> includeInternalHistory || !h.isInternal())
                .map(this::toHistoryDto)
                .toList();

        return OrderDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .customerId(order.getCustomer().getId())
                .customerName(order.getCustomer().getFullName())
                .customerEmail(order.getCustomer().getEmail())
                .customerPhone(order.getCustomer().getPhoneNumber())
                .customerBusinessName(customerProfile != null ? customerProfile.getBusinessName() : null)
                .orderStatus(order.getOrderStatus())
                .paymentStatus(order.getPaymentStatus())
                .paymentMethod(order.getPaymentMethod())
                .deliveryMethod(order.getDeliveryMethod())
                .deliveryZoneId(order.getDeliveryZone() != null ? order.getDeliveryZone().getId() : null)
                .deliveryZoneName(order.getDeliveryZone() != null ? order.getDeliveryZone().getZoneName() : null)
                .deliverySlotId(order.getDeliverySlot() != null ? order.getDeliverySlot().getId() : null)
                .scheduledSlotLabel(order.getScheduledSlotLabel())
                .scheduledDeliveryDate(order.getScheduledDeliveryDate())
                .deliveryAddressSnapshot(order.getDeliveryAddressSnapshot())
                .billingAddressSnapshot(order.getBillingAddressSnapshot())
                .customerNotes(order.getCustomerNotes())
                .deliveryInstructions(order.getDeliveryInstructions())
                .priority(order.getPriority())
                .fulfillmentDeadline(order.getFulfillmentDeadline())
                .internalNotes(includeInternalHistory ? order.getInternalNotes() : null)
                .issueFlag(order.isIssueFlag())
                .issueSummary(order.getIssueSummary())
                .amendmentNotes(order.getAmendmentNotes())
                .sourceQuotationId(order.getSourceQuotationId())
                .cogsAmount(includeInternalHistory ? order.getCogsAmount() : null)
                .baseSubtotal(order.getBaseSubtotal())
                .subtotal(order.getSubtotal())
                .discountAmount(order.getDiscountAmount())
                .taxableSubtotal(order.getTaxableSubtotal())
                .cgstAmount(order.getCgstAmount())
                .sgstAmount(order.getSgstAmount())
                .igstAmount(order.getIgstAmount())
                .utgstAmount(order.getUtgstAmount())
                .taxAmount(order.getTaxAmount())
                .placeOfSupply(order.getPlaceOfSupply())
                .totalWeightKg(order.getTotalWeightKg())
                .deliveryCharge(order.getDeliveryCharge())
                .totalAmount(order.getTotalAmount())
                .currency(order.getCurrency())
                .cancellationReason(order.getCancellationReason())
                .cancellationRemarks(order.getCancellationRemarks())
                .cancellable(CANCELLABLE_ORDER_STATUSES.contains(order.getOrderStatus()))
                .placedAt(order.getPlacedAt())
                .confirmedAt(order.getConfirmedAt())
                .packedAt(order.getPackedAt())
                .dispatchedAt(order.getDispatchedAt())
                .deliveredAt(order.getDeliveredAt())
                .cancelledAt(order.getCancelledAt())
                .expiredAt(order.getExpiredAt())
                .reservationExpiresAt(reservation != null ? reservation.getExpiresAt() : null)
                .items(itemDtos)
                .fulfillments(fulfillmentDtos)
                .timeline(timeline)
                .payments(payments.stream().map(this::toPaymentDto).toList())
                .build();
    }

    public OrderItemDto toItemDto(OrderItem item) {
        return OrderItemDto.builder()
                .id(item.getId())
                .productId(item.getProduct().getId())
                .productSlug(item.getProduct().getSlug())
                .supplierId(item.getSupplier().getId())
                .supplierName(item.getSupplier().getSupplierName())
                .fulfillmentId(item.getFulfillment() != null ? item.getFulfillment().getId() : null)
                .productNameSnapshot(item.getProductNameSnapshot())
                .skuSnapshot(item.getSkuSnapshot())
                .productImageUrl(item.getProductImageUrl())
                .qualityGradeSnapshot(item.getQualityGradeSnapshot())
                .quantity(item.getQuantity())
                .unit(item.getUnit())
                .baseUnitPrice(item.getBaseUnitPrice())
                .unitPrice(item.getUnitPrice())
                .discountAmount(item.getDiscountAmount())
                .taxRate(item.getTaxRate())
                .taxAmount(item.getTaxAmount())
                .totalPrice(item.getTotalPrice())
                .fulfillmentStatus(item.getFulfillmentStatus())
                .build();
    }

    public OrderFulfillmentDto toFulfillmentDto(OrderFulfillment fulfillment, List<OrderItemDto> items) {
        Order order = fulfillment.getOrder();
        return OrderFulfillmentDto.builder()
                .id(fulfillment.getId())
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .supplierId(fulfillment.getSupplier().getId())
                .supplierName(fulfillment.getSupplier().getSupplierName())
                .fulfillmentNumber(fulfillment.getFulfillmentNumber())
                .fulfillmentStatus(fulfillment.getFulfillmentStatus())
                .subtotal(fulfillment.getSubtotal())
                .discountAmount(fulfillment.getDiscountAmount())
                .taxAmount(fulfillment.getTaxAmount())
                .supplierNotes(fulfillment.getSupplierNotes())
                .customerName(order.getCustomer().getFullName())
                .customerPhone(order.getCustomer().getPhoneNumber())
                .deliveryAddressSnapshot(order.getDeliveryAddressSnapshot())
                .scheduledDeliveryDate(order.getScheduledDeliveryDate())
                .scheduledSlotLabel(order.getScheduledSlotLabel())
                .placedAt(order.getPlacedAt())
                .confirmedAt(fulfillment.getConfirmedAt())
                .packedAt(fulfillment.getPackedAt())
                .dispatchedAt(fulfillment.getDispatchedAt())
                .deliveredAt(fulfillment.getDeliveredAt())
                .cancelledAt(fulfillment.getCancelledAt())
                .items(items)
                .build();
    }

    public OrderStatusHistoryDto toHistoryDto(OrderStatusHistory h) {
        return OrderStatusHistoryDto.builder()
                .id(h.getId())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .changedById(h.getChangedBy() != null ? h.getChangedBy().getId() : null)
                .changedByName(h.getChangedBy() != null ? h.getChangedBy().getFullName() : "System")
                .actorRole(h.getActorRole())
                .reason(h.getReason())
                .customerVisibleMessage(h.getCustomerVisibleMessage())
                .remarks(h.getRemarks())
                .internal(h.isInternal())
                .createdAt(h.getCreatedAt())
                .build();
    }

    public PaymentSummaryDto toPaymentDto(Payment p) {
        return PaymentSummaryDto.builder()
                .id(p.getId())
                .transactionReference(p.getTransactionReference())
                .paymentMethod(p.getPaymentMethod())
                .paymentStatus(p.getPaymentStatus())
                .amount(p.getAmount())
                .currency(p.getCurrency())
                .collectedAt(p.getCollectedAt())
                .paidAt(p.getPaidAt())
                .remarks(p.getRemarks())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
