package com.freshbulk.service;

import com.freshbulk.config.InventoryProperties;
import com.freshbulk.dto.inventory.InventoryBatchDto;
import com.freshbulk.dto.inventory.InventoryMovementDto;
import com.freshbulk.dto.inventory.WastageRecordDto;
import com.freshbulk.dto.report.InventoryDashboardDto;
import com.freshbulk.entity.Category;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.WastageRecord;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.enums.ProductUnit;
import com.freshbulk.enums.WastageReason;
import com.freshbulk.repository.CategoryRepository;
import com.freshbulk.repository.InventoryAlertRepository;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.WastageRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Computes unit-safe inventory dashboard analytics and formula-injection-safe CSV exports.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryReportService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryBatchRepository batchRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryAlertRepository alertRepository;
    private final WastageRecordRepository wastageRecordRepository;
    private final InventoryManagementService inventoryManagementService;
    private final WastageService wastageService;
    private final InventoryProperties inventoryProperties;

    public InventoryDashboardDto getDashboardMetrics(Long supplierId, boolean includeCostValuation) {
        List<Product> products = supplierId != null
                ? productRepository.findBySupplierId(supplierId)
                : productRepository.findAll();

        LocalDate today = LocalDate.now(ZoneId.of(inventoryProperties.getBusinessTimezone()));
        LocalDate expiringCutoff = today.plusDays(inventoryProperties.getExpiringSoonDays());

        long active = 0;
        long pending = 0;
        long draft = 0;
        long rejected = 0;
        long lowStock = 0;
        long outOfStock = 0;
        long expiringSoonBatches = 0;
        long expiredBatches = 0;
        BigDecimal totalValuation = BigDecimal.ZERO;

        Map<ProductUnit, UnitAccumulator> byUnit = new EnumMap<>(ProductUnit.class);

        for (Product p : products) {
            if (p.getProductStatus() == ProductStatus.ACTIVE) active++;
            else if (p.getProductStatus() == ProductStatus.PENDING_APPROVAL) pending++;
            else if (p.getProductStatus() == ProductStatus.DRAFT) draft++;
            else if (p.getProductStatus() == ProductStatus.REJECTED) rejected++;

            List<InventoryBatch> batches = batchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(p.getId());
            BigDecimal avail = BigDecimal.ZERO;
            BigDecimal reserved = BigDecimal.ZERO;

            for (InventoryBatch b : batches) {
                if (b.getBatchStatus() == BatchStatus.EXPIRED) {
                    expiredBatches++;
                    continue;
                }
                if ((b.getBatchStatus() == BatchStatus.AVAILABLE || b.getBatchStatus() == BatchStatus.LOW_STOCK)
                        && (b.getExpiryDate() == null || !b.getExpiryDate().isBefore(today))) {
                    avail = avail.add(b.getAvailableQuantity());
                    reserved = reserved.add(b.getReservedQuantity());
                    if (b.getSellableQuantity().compareTo(BigDecimal.ZERO) > 0) {
                        if (b.getExpiryDate() != null && !b.getExpiryDate().isAfter(expiringCutoff)) {
                            expiringSoonBatches++;
                        }
                        if (includeCostValuation) {
                            totalValuation = totalValuation.add(
                                    b.getAvailableQuantity().multiply(b.getPurchasePrice()));
                        }
                    }
                }
            }

            BigDecimal sellable = avail.subtract(reserved).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
            BigDecimal threshold = p.getLowStockThreshold() != null
                    ? p.getLowStockThreshold()
                    : inventoryProperties.getDefaultLowStockThreshold();

            if (p.getProductStatus() != ProductStatus.ARCHIVED) {
                if (sellable.compareTo(BigDecimal.ZERO) <= 0) {
                    outOfStock++;
                } else if (sellable.compareTo(threshold) <= 0) {
                    lowStock++;
                }
            }

            UnitAccumulator acc = byUnit.computeIfAbsent(p.getBaseUnit(), ignored -> new UnitAccumulator());
            acc.productCount++;
            acc.available = acc.available.add(avail);
            acc.reserved = acc.reserved.add(reserved);
            acc.sellable = acc.sellable.add(sellable);
        }

        List<InventoryDashboardDto.UnitStockSummary> unitSummaries = byUnit.entrySet().stream()
                .map(e -> InventoryDashboardDto.UnitStockSummary.builder()
                        .unit(e.getKey())
                        .productCount(e.getValue().productCount)
                        .totalAvailableStock(e.getValue().available.setScale(3, RoundingMode.HALF_UP))
                        .totalReservedStock(e.getValue().reserved.setScale(3, RoundingMode.HALF_UP))
                        .totalSellableStock(e.getValue().sellable.setScale(3, RoundingMode.HALF_UP))
                        .build())
                .toList();

        List<InventoryDashboardDto.CategoryDistribution> categoryDist = new ArrayList<>();
        for (Category cat : categoryRepository.findAllByOrderByDisplayOrderAscNameAsc()) {
            long totalInCat = products.stream().filter(p -> p.getCategory().getId().equals(cat.getId())).count();
            long activeInCat = products.stream().filter(p -> p.getCategory().getId().equals(cat.getId())
                    && p.getProductStatus() == ProductStatus.ACTIVE).count();
            if (totalInCat > 0 || supplierId == null) {
                categoryDist.add(InventoryDashboardDto.CategoryDistribution.builder()
                        .categoryName(cat.getName())
                        .productCount(totalInCat)
                        .activeProductCount(activeInCat)
                        .build());
            }
        }

        List<WastageRecord> wastageRecords = wastageRecordRepository
                .searchWastage(supplierId, null, null, null, null, Pageable.unpaged())
                .getContent();
        Map<WastageReason, WastageAcc> wastageMap = new EnumMap<>(WastageReason.class);
        BigDecimal totalWastageCost = BigDecimal.ZERO;
        for (WastageRecord w : wastageRecords) {
            WastageAcc acc = wastageMap.computeIfAbsent(w.getReason(), ignored -> new WastageAcc());
            acc.count++;
            acc.cost = acc.cost.add(w.getEstimatedCostImpact());
            totalWastageCost = totalWastageCost.add(w.getEstimatedCostImpact());
        }
        List<InventoryDashboardDto.WastageSummary> wastageByReason = wastageMap.entrySet().stream()
                .map(e -> InventoryDashboardDto.WastageSummary.builder()
                        .reason(e.getKey())
                        .recordCount(e.getValue().count)
                        .totalCostImpact(includeCostValuation ? e.getValue().cost.setScale(2, RoundingMode.HALF_UP) : null)
                        .build())
                .toList();

        long openAlerts = supplierId != null
                ? alertRepository.countBySupplierIdAndAlertStatus(supplierId, AlertStatus.OPEN)
                : alertRepository.countByAlertStatus(AlertStatus.OPEN);

        List<InventoryMovementDto> recentMovements = movementRepository
                .searchMovements(supplierId, null, null, null, null, null, PageRequest.of(0, 10))
                .getContent()
                .stream()
                .map(inventoryManagementService::toMovementDto)
                .toList();

        return InventoryDashboardDto.builder()
                .totalProducts(products.size())
                .activeProducts(active)
                .pendingApprovalProducts(pending)
                .draftProducts(draft)
                .rejectedProducts(rejected)
                .lowStockCount(lowStock)
                .outOfStockCount(outOfStock)
                .expiringSoonBatchCount(expiringSoonBatches)
                .expiredBatchCount(expiredBatches)
                .openAlertCount(openAlerts)
                .totalWastageRecords(wastageRecords.size())
                .totalWastageCostImpact(includeCostValuation ? totalWastageCost.setScale(2, RoundingMode.HALF_UP) : null)
                .totalInventoryValuation(includeCostValuation ? totalValuation.setScale(2, RoundingMode.HALF_UP) : null)
                .stockByUnit(unitSummaries)
                .categoryDistribution(categoryDist)
                .wastageByReason(wastageByReason)
                .recentMovements(recentMovements)
                .build();
    }

    public String exportBatchesCsv(Long supplierId, boolean includeCost) {
        List<InventoryBatchDto> batches = inventoryManagementService
                .searchBatches(supplierId, null, null, null, includeCost, PageRequest.of(0, 2000))
                .getContent();

        StringBuilder sb = new StringBuilder();
        sb.append("Batch Number,Product,SKU,Supplier,Unit,Received Qty,Available Qty,Reserved Qty,Sellable Qty,Status,Received Date,Expiry Date");
        if (includeCost) {
            sb.append(",Purchase Price");
        }
        sb.append('\n');

        for (InventoryBatchDto b : batches) {
            sb.append(csvCell(b.getBatchNumber())).append(',')
                    .append(csvCell(b.getProductName())).append(',')
                    .append(csvCell(b.getProductSku())).append(',')
                    .append(csvCell(b.getSupplierName())).append(',')
                    .append(csvCell(b.getUnitOfMeasure() != null ? b.getUnitOfMeasure().name() : "")).append(',')
                    .append(b.getReceivedQuantity()).append(',')
                    .append(b.getAvailableQuantity()).append(',')
                    .append(b.getReservedQuantity()).append(',')
                    .append(b.getSellableQuantity()).append(',')
                    .append(csvCell(b.getBatchStatus() != null ? b.getBatchStatus().name() : "")).append(',')
                    .append(csvCell(b.getReceivedDate() != null ? b.getReceivedDate().toString() : "")).append(',')
                    .append(csvCell(b.getExpiryDate() != null ? b.getExpiryDate().toString() : ""));
            if (includeCost) {
                sb.append(',').append(b.getPurchasePrice() != null ? b.getPurchasePrice() : "0.00");
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    public String exportWastageCsv(Long supplierId, boolean includeCost) {
        List<WastageRecordDto> records = wastageService
                .searchWastage(supplierId, null, null, null, null, includeCost, PageRequest.of(0, 2000))
                .getContent();

        StringBuilder sb = new StringBuilder();
        sb.append("Wastage Date,Product,SKU,Batch Number,Supplier,Quantity,Unit,Reason,Description,Recorded By");
        if (includeCost) {
            sb.append(",Estimated Cost Impact");
        }
        sb.append('\n');

        for (WastageRecordDto r : records) {
            sb.append(csvCell(r.getWastageDate() != null ? r.getWastageDate().toString() : "")).append(',')
                    .append(csvCell(r.getProductName())).append(',')
                    .append(csvCell(r.getProductSku())).append(',')
                    .append(csvCell(r.getBatchNumber())).append(',')
                    .append(csvCell(r.getSupplierName())).append(',')
                    .append(r.getWastedQuantity()).append(',')
                    .append(csvCell(r.getUnit() != null ? r.getUnit().name() : "")).append(',')
                    .append(csvCell(r.getReason() != null ? r.getReason().name() : "")).append(',')
                    .append(csvCell(r.getDescription())).append(',')
                    .append(csvCell(r.getRecordedByName()));
            if (includeCost) {
                sb.append(',').append(r.getEstimatedCostImpact() != null ? r.getEstimatedCostImpact() : "0.00");
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    /**
     * Sanitizes CSV values against Excel/LibreOffice formula injection (=, +, -, @, tab, CR).
     */
    private String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String trimmed = raw.replace("\r", " ").replace("\n", " ");
        if (!trimmed.isEmpty()) {
            char first = trimmed.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                trimmed = "'" + trimmed;
            }
        }
        return "\"" + trimmed.replace("\"", "\"\"") + "\"";
    }

    private static final class UnitAccumulator {
        long productCount = 0;
        BigDecimal available = BigDecimal.ZERO;
        BigDecimal reserved = BigDecimal.ZERO;
        BigDecimal sellable = BigDecimal.ZERO;
    }

    private static final class WastageAcc {
        long count = 0;
        BigDecimal cost = BigDecimal.ZERO;
    }
}
