package com.freshbulk.service;

import com.freshbulk.dto.order.OrderReportDto;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderFulfillment;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.enums.OrderStatus;
import com.freshbulk.enums.PaymentStatus;
import com.freshbulk.repository.OrderFulfillmentRepository;
import com.freshbulk.repository.OrderItemRepository;
import com.freshbulk.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates platform wholesale order analytics and CSV exports with CSV formula-injection protection.
 */
@Service
@RequiredArgsConstructor
public class OrderReportService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderFulfillmentRepository fulfillmentRepository;

    @Transactional(readOnly = true)
    public OrderReportDto generateReport(Instant fromInstant, Instant toInstant) {
        Instant start = fromInstant != null ? fromInstant : Instant.now().minus(30, ChronoUnit.DAYS);
        Instant end = toInstant != null ? toInstant : Instant.now();

        List<Order> orders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(start, end);

        long activeOrders = 0;
        long placed = 0;
        long confirmed = 0;
        long dispatched = 0;
        long delivered = 0;
        long cancelled = 0;

        BigDecimal grossOrderValue = BigDecimal.ZERO;
        BigDecimal netMerchandiseRevenue = BigDecimal.ZERO;
        BigDecimal totalDiscounts = BigDecimal.ZERO;
        BigDecimal totalDelivery = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        BigDecimal codPending = BigDecimal.ZERO;
        BigDecimal codCollected = BigDecimal.ZERO;

        Map<String, Long> statusBreakdown = new LinkedHashMap<>();
        Map<Long, ProductAgg> productMap = new HashMap<>();
        Map<Long, SupplierAgg> supplierMap = new HashMap<>();

        for (Order o : orders) {
            OrderStatus status = o.getOrderStatus();
            statusBreakdown.merge(status.name(), 1L, Long::sum);

            boolean isCancelledLike = status == OrderStatus.CANCELLED
                    || status == OrderStatus.REJECTED
                    || status == OrderStatus.EXPIRED;

            if (status == OrderStatus.PLACED || status == OrderStatus.PENDING) placed++;
            if (status == OrderStatus.CONFIRMED || status == OrderStatus.PACKED || status == OrderStatus.READY_FOR_DISPATCH) confirmed++;
            if (status == OrderStatus.DISPATCHED || status == OrderStatus.OUT_FOR_DELIVERY) dispatched++;
            if (status == OrderStatus.DELIVERED) delivered++;
            if (isCancelledLike) {
                cancelled++;
            } else {
                activeOrders++;
                grossOrderValue = grossOrderValue.add(o.getTotalAmount());
                netMerchandiseRevenue = netMerchandiseRevenue.add(o.getSubtotal());
                totalDiscounts = totalDiscounts.add(o.getDiscountAmount());
                totalDelivery = totalDelivery.add(o.getDeliveryCharge());
                totalTax = totalTax.add(o.getTaxAmount());

                if (o.getPaymentStatus() == PaymentStatus.COLLECTED || o.getPaymentStatus() == PaymentStatus.PAID) {
                    codCollected = codCollected.add(o.getTotalAmount());
                } else {
                    codPending = codPending.add(o.getTotalAmount());
                }

                for (OrderItem oi : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                    ProductAgg agg = productMap.computeIfAbsent(
                            oi.getProduct().getId(),
                            id -> new ProductAgg(id, oi.getProductNameSnapshot(), oi.getSkuSnapshot())
                    );
                    agg.qty = agg.qty.add(oi.getQuantity());
                    agg.rev = agg.rev.add(oi.getTotalPrice());
                    agg.lines++;
                }

                for (OrderFulfillment f : fulfillmentRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                    SupplierAgg sag = supplierMap.computeIfAbsent(
                            f.getSupplier().getId(),
                            id -> new SupplierAgg(id, f.getSupplier().getSupplierName())
                    );
                    sag.count++;
                    sag.subtotal = sag.subtotal.add(f.getSubtotal());
                    if (f.getFulfillmentStatus().name().equals("DISPATCHED")
                            || f.getFulfillmentStatus().name().equals("DELIVERED")) {
                        sag.dispatchedOrDelivered++;
                    }
                }
            }
        }

        List<OrderReportDto.TopOrderedProductDto> topProducts = productMap.values().stream()
                .sorted(Comparator.comparing((ProductAgg a) -> a.rev).reversed())
                .limit(10)
                .map(a -> OrderReportDto.TopOrderedProductDto.builder()
                        .productId(a.productId)
                        .productName(a.name)
                        .sku(a.sku)
                        .totalQuantity(a.qty.setScale(3, RoundingMode.HALF_UP))
                        .totalRevenue(a.rev.setScale(2, RoundingMode.HALF_UP))
                        .orderLinesCount(a.lines)
                        .build())
                .toList();

        List<OrderReportDto.SupplierOrderSummaryDto> supplierBreakdown = supplierMap.values().stream()
                .sorted(Comparator.comparing((SupplierAgg s) -> s.subtotal).reversed())
                .map(s -> OrderReportDto.SupplierOrderSummaryDto.builder()
                        .supplierId(s.supplierId)
                        .supplierName(s.supplierName)
                        .fulfillmentCount(s.count)
                        .totalSubtotal(s.subtotal.setScale(2, RoundingMode.HALF_UP))
                        .dispatchedOrDeliveredCount(s.dispatchedOrDelivered)
                        .build())
                .toList();

        return OrderReportDto.builder()
                .totalOrders(orders.size())
                .activeOrders(activeOrders)
                .placedOrders(placed)
                .confirmedOrders(confirmed)
                .dispatchedOrders(dispatched)
                .deliveredOrders(delivered)
                .cancelledOrders(cancelled)
                .grossOrderValue(grossOrderValue.setScale(2, RoundingMode.HALF_UP))
                .netMerchandiseRevenue(netMerchandiseRevenue.setScale(2, RoundingMode.HALF_UP))
                .totalWholesaleDiscounts(totalDiscounts.setScale(2, RoundingMode.HALF_UP))
                .totalDeliveryCharges(totalDelivery.setScale(2, RoundingMode.HALF_UP))
                .totalTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP))
                .codPendingAmount(codPending.setScale(2, RoundingMode.HALF_UP))
                .codCollectedAmount(codCollected.setScale(2, RoundingMode.HALF_UP))
                .statusBreakdown(statusBreakdown)
                .topProducts(topProducts)
                .supplierBreakdown(supplierBreakdown)
                .build();
    }

    @Transactional(readOnly = true)
    public String exportOrdersCsv(Instant fromInstant, Instant toInstant) {
        Instant start = fromInstant != null ? fromInstant : Instant.now().minus(30, ChronoUnit.DAYS);
        Instant end = toInstant != null ? toInstant : Instant.now();
        List<Order> orders = orderRepository.findByPlacedAtBetweenOrderByPlacedAtDesc(start, end);

        StringBuilder csv = new StringBuilder();
        csv.append("OrderNumber,PlacedAtUtc,CustomerName,CustomerEmail,OrderStatus,PaymentMethod,PaymentStatus,DeliveryMethod,ScheduledDeliveryDate,Subtotal,Discount,Tax,DeliveryCharge,TotalAmount,Currency\n");
        for (Order o : orders) {
            csv.append(csvCell(o.getOrderNumber())).append(',')
                    .append(csvCell(o.getPlacedAt() != null ? o.getPlacedAt().toString() : "")).append(',')
                    .append(csvCell(o.getCustomer().getFullName())).append(',')
                    .append(csvCell(o.getCustomer().getEmail())).append(',')
                    .append(csvCell(o.getOrderStatus().name())).append(',')
                    .append(csvCell(o.getPaymentMethod().name())).append(',')
                    .append(csvCell(o.getPaymentStatus().name())).append(',')
                    .append(csvCell(o.getDeliveryMethod().name())).append(',')
                    .append(csvCell(o.getScheduledDeliveryDate() != null ? o.getScheduledDeliveryDate().toString() : "")).append(',')
                    .append(csvCell(o.getSubtotal().toPlainString())).append(',')
                    .append(csvCell(o.getDiscountAmount().toPlainString())).append(',')
                    .append(csvCell(o.getTaxAmount().toPlainString())).append(',')
                    .append(csvCell(o.getDeliveryCharge().toPlainString())).append(',')
                    .append(csvCell(o.getTotalAmount().toPlainString())).append(',')
                    .append(csvCell(o.getCurrency()))
                    .append('\n');
        }
        return csv.toString();
    }

    private String csvCell(String value) {
        if (value == null) {
            return "\"\"";
        }
        String sanitized = value.replace("\r", " ").replace("\n", " ");
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }

    private static final class ProductAgg {
        final Long productId;
        final String name;
        final String sku;
        BigDecimal qty = BigDecimal.ZERO;
        BigDecimal rev = BigDecimal.ZERO;
        long lines = 0;

        ProductAgg(Long productId, String name, String sku) {
            this.productId = productId;
            this.name = name;
            this.sku = sku;
        }
    }

    private static final class SupplierAgg {
        final Long supplierId;
        final String supplierName;
        long count = 0;
        BigDecimal subtotal = BigDecimal.ZERO;
        long dispatchedOrDelivered = 0;

        SupplierAgg(Long supplierId, String supplierName) {
            this.supplierId = supplierId;
            this.supplierName = supplierName;
        }
    }
}
