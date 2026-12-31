package com.freshbulk.dto.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderReportDto {
    private long totalOrders;
    private long activeOrders;
    private long placedOrders;
    private long confirmedOrders;
    private long dispatchedOrders;
    private long deliveredOrders;
    private long cancelledOrders;
    private BigDecimal grossOrderValue;
    private BigDecimal netMerchandiseRevenue;
    private BigDecimal totalWholesaleDiscounts;
    private BigDecimal totalDeliveryCharges;
    private BigDecimal totalTaxAmount;
    private BigDecimal codPendingAmount;
    private BigDecimal codCollectedAmount;
    private Map<String, Long> statusBreakdown;
    private List<TopOrderedProductDto> topProducts;
    private List<SupplierOrderSummaryDto> supplierBreakdown;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopOrderedProductDto {
        private Long productId;
        private String productName;
        private String sku;
        private BigDecimal totalQuantity;
        private BigDecimal totalRevenue;
        private long orderLinesCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplierOrderSummaryDto {
        private Long supplierId;
        private String supplierName;
        private long fulfillmentCount;
        private BigDecimal totalSubtotal;
        private long dispatchedOrDeliveredCount;
    }
}
