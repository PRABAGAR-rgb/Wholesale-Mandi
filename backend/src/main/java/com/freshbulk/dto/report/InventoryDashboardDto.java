package com.freshbulk.dto.report;

import com.freshbulk.dto.inventory.InventoryMovementDto;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.WastageReason;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryDashboardDto {

    private long totalProducts;
    private long activeProducts;
    private long pendingApprovalProducts;
    private long draftProducts;
    private long rejectedProducts;
    private long lowStockCount;
    private long outOfStockCount;
    private long expiringSoonBatchCount;
    private long expiredBatchCount;
    private long openAlertCount;
    private long totalWastageRecords;
    private BigDecimal totalWastageCostImpact;
    private BigDecimal totalInventoryValuation;
    private List<UnitStockSummary> stockByUnit;
    private List<CategoryDistribution> categoryDistribution;
    private List<WastageSummary> wastageByReason;
    private List<InventoryMovementDto> recentMovements;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UnitStockSummary {
        private ProductUnit unit;
        private long productCount;
        private BigDecimal totalAvailableStock;
        private BigDecimal totalReservedStock;
        private BigDecimal totalSellableStock;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryDistribution {
        private String categoryName;
        private long productCount;
        private long activeProductCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WastageSummary {
        private WastageReason reason;
        private long recordCount;
        private BigDecimal totalCostImpact;
    }
}
