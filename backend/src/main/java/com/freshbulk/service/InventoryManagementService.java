package com.freshbulk.service;

import com.freshbulk.config.InventoryProperties;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.inventory.InventoryBatchDto;
import com.freshbulk.dto.inventory.InventoryMovementDto;
import com.freshbulk.dto.inventory.InventorySummaryDto;
import com.freshbulk.dto.inventory.StockAdjustmentRequest;
import com.freshbulk.dto.inventory.StockReceiveRequest;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.User;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.FreshnessLevel;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.ProductStatus;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.DuplicateResourceException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Transactional batch inventory engine with negative-stock prevention,
 * append-only movement auditing, pessimistic/optimistic concurrency locking,
 * and FEFO/FIFO allocation support for Phase 6.
 */
@Service
@RequiredArgsConstructor
public class InventoryManagementService implements InventoryReservationService {

    private static final DateTimeFormatter BATCH_DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final ProductRepository productRepository;
    private final InventoryBatchRepository batchRepository;
    private final InventoryMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final InventoryAlertService alertService;
    private final CatalogAuditService catalogAuditService;
    private final InventoryProperties inventoryProperties;

    @Transactional
    public InventoryBatchDto receiveStock(
            StockReceiveRequest req,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        Product product = productRepository.findByIdWithDetails(req.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + req.getProductId()));
        if (requiredSupplierId != null && !product.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ForbiddenActionException("You can only receive stock for your own products");
        }
        if (product.getProductStatus() == ProductStatus.ARCHIVED) {
            throw new BadRequestException("Cannot receive stock for an archived product");
        }

        LocalDate today = LocalDate.now(ZoneId.of(inventoryProperties.getBusinessTimezone()));
        LocalDate receivedDate = req.getReceivedDate() != null ? req.getReceivedDate() : today;
        if (req.getExpiryDate() != null && req.getExpiryDate().isBefore(receivedDate)) {
            throw new BadRequestException("Expiry date cannot be earlier than received date");
        }
        if (req.getExpiryDate() != null && req.getExpiryDate().isBefore(today)) {
            throw new BadRequestException("Cannot receive an already-expired vegetable batch");
        }

        BigDecimal qty = req.getQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal cost = req.getPurchaseCostPerUnit().setScale(2, RoundingMode.HALF_UP);
        String batchNumber = resolveBatchNumber(product, req.getBatchNumber(), today);

        if (batchRepository.findByProductIdAndBatchNumber(product.getId(), batchNumber).isPresent()) {
            throw new DuplicateResourceException("Batch number already exists for this product: " + batchNumber);
        }

        BigDecimal stockBefore = calculateCurrentSellable(product.getId());

        InventoryBatch batch = new InventoryBatch();
        batch.setProduct(product);
        batch.setSupplier(product.getSupplier());
        batch.setBatchNumber(batchNumber);
        batch.setUnitOfMeasure(product.getBaseUnit());
        batch.setReceivedQuantity(qty);
        batch.setAvailableQuantity(qty);
        batch.setReservedQuantity(new BigDecimal("0.000"));
        batch.setDamagedQuantity(new BigDecimal("0.000"));
        batch.setPurchasePrice(cost);
        batch.setHarvestDate(req.getHarvestDate());
        batch.setReceivedDate(receivedDate);
        batch.setExpiryDate(req.getExpiryDate());
        batch.setQualityGrade(req.getQualityGrade() != null ? req.getQualityGrade() : product.getQualityGrade());
        batch.setFreshnessLevel(req.getFreshnessLevel() != null ? req.getFreshnessLevel() : FreshnessLevel.FRESH);
        batch.setStorageLocation(StringUtils.hasText(req.getStorageLocation()) ? req.getStorageLocation().trim() : null);
        batch.setInspectionNotes(StringUtils.hasText(req.getInspectionNotes()) ? req.getInspectionNotes().trim() : null);
        batch.setBatchStatus(BatchStatus.AVAILABLE);
        InventoryBatch savedBatch = batchRepository.save(batch);

        BigDecimal stockAfter = stockBefore.add(qty).setScale(3, RoundingMode.HALF_UP);
        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;

        InventoryMovement movement = new InventoryMovement();
        movement.setProduct(product);
        movement.setInventoryBatch(savedBatch);
        movement.setMovementType(req.isOpeningStock() ? InventoryMovementType.OPENING_STOCK : InventoryMovementType.STOCK_IN);
        movement.setQuantity(qty);
        movement.setStockBefore(stockBefore);
        movement.setStockAfter(stockAfter);
        movement.setReferenceType("BATCH_RECEIVE");
        movement.setReferenceId(savedBatch.getId());
        movement.setReason(req.isOpeningStock() ? "Initial opening stock" : "Batch stock received");
        movement.setRemarks(savedBatch.getInspectionNotes());
        movement.setPerformedBy(actor);
        movementRepository.save(movement);

        if (product.getProductStatus() == ProductStatus.OUT_OF_STOCK && stockAfter.compareTo(BigDecimal.ZERO) > 0) {
            product.setProductStatus(ProductStatus.ACTIVE);
            productRepository.save(product);
        }

        alertService.evaluateProductStockAlerts(product, stockAfter, actorUserId);

        catalogAuditService.record(
                actorUserId,
                "STOCK_RECEIVED",
                "INVENTORY_BATCH",
                savedBatch.getId(),
                Map.of("productStock", stockBefore),
                Map.of("batchNumber", savedBatch.getBatchNumber(), "receivedQty", qty, "productStock", stockAfter),
                movement.getReason(),
                httpRequest
        );

        return toBatchDto(savedBatch, true);
    }

    @Transactional
    public InventoryBatchDto adjustStock(
            StockAdjustmentRequest req,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        if (req.getAdjustmentType() != InventoryMovementType.ADJUSTMENT_IN
                && req.getAdjustmentType() != InventoryMovementType.ADJUSTMENT_OUT
                && req.getAdjustmentType() != InventoryMovementType.RETURN
                && req.getAdjustmentType() != InventoryMovementType.RETURNED) {
            throw new BadRequestException(
                    "Adjustment type must be ADJUSTMENT_IN, ADJUSTMENT_OUT, or RETURN");
        }

        InventoryBatch batch = batchRepository.findByIdForUpdate(req.getBatchId())
                .orElseThrow(() -> new ResourceNotFoundException("Inventory batch not found: " + req.getBatchId()));
        Product product = batch.getProduct();
        if (requiredSupplierId != null && !product.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ForbiddenActionException("You can only adjust stock for your own inventory");
        }
        if (batch.getBatchStatus() == BatchStatus.EXPIRED || batch.getBatchStatus() == BatchStatus.REJECTED) {
            throw new BadRequestException("Cannot adjust stock on an EXPIRED or REJECTED batch");
        }

        BigDecimal delta = req.getQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal productBefore = calculateCurrentSellable(product.getId());
        BigDecimal batchSellable = batch.getSellableQuantity();

        boolean isPositive = req.getAdjustmentType() == InventoryMovementType.ADJUSTMENT_IN
                || req.getAdjustmentType() == InventoryMovementType.RETURN
                || req.getAdjustmentType() == InventoryMovementType.RETURNED;

        BigDecimal newAvailable;
        BigDecimal productAfter;
        if (isPositive) {
            newAvailable = batch.getAvailableQuantity().add(delta).setScale(3, RoundingMode.HALF_UP);
            productAfter = productBefore.add(delta).setScale(3, RoundingMode.HALF_UP);
        } else {
            if (delta.compareTo(batchSellable) > 0) {
                throw new BadRequestException(
                        "Cannot decrease stock by " + delta + " — only " + batchSellable + " sellable units remain in this batch");
            }
            newAvailable = batch.getAvailableQuantity().subtract(delta).setScale(3, RoundingMode.HALF_UP);
            if (newAvailable.compareTo(batch.getReservedQuantity()) < 0) {
                throw new BadRequestException("Available stock cannot drop below reserved stock");
            }
            productAfter = productBefore.subtract(delta).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
        }

        batch.setAvailableQuantity(newAvailable);
        refreshBatchStatusFromQuantities(batch, product.getLowStockThreshold());
        InventoryBatch savedBatch = batchRepository.save(batch);

        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        InventoryMovement movement = new InventoryMovement();
        movement.setProduct(product);
        movement.setInventoryBatch(savedBatch);
        movement.setMovementType(req.getAdjustmentType());
        movement.setQuantity(delta);
        movement.setStockBefore(productBefore);
        movement.setStockAfter(productAfter);
        movement.setReferenceType("STOCK_ADJUSTMENT");
        movement.setReferenceId(savedBatch.getId());
        movement.setReason(req.getReason().trim());
        movement.setRemarks(StringUtils.hasText(req.getRemarks()) ? req.getRemarks().trim() : null);
        movement.setPerformedBy(actor);
        movementRepository.save(movement);

        if (product.getProductStatus() == ProductStatus.OUT_OF_STOCK && productAfter.compareTo(BigDecimal.ZERO) > 0) {
            product.setProductStatus(ProductStatus.ACTIVE);
            productRepository.save(product);
        }

        alertService.evaluateProductStockAlerts(product, productAfter, actorUserId);

        catalogAuditService.record(
                actorUserId,
                "STOCK_ADJUSTED",
                "INVENTORY_BATCH",
                savedBatch.getId(),
                Map.of("productStock", productBefore, "batchAvailable", batch.getAvailableQuantity()),
                Map.of("productStock", productAfter, "batchAvailable", newAvailable, "type", req.getAdjustmentType().name()),
                req.getReason().trim(),
                httpRequest
        );

        return toBatchDto(savedBatch, true);
    }

    @Transactional(readOnly = true)
    public PagedResponse<InventorySummaryDto> getInventorySummaries(
            Long supplierId,
            Long categoryId,
            String search,
            String stockFilter,
            Pageable pageable
    ) {
        String cleanSearch = StringUtils.hasText(search) ? search.trim() : null;
        Page<Product> page = productRepository.filterManagementProducts(
                categoryId, supplierId, null, cleanSearch, pageable);

        LocalDate today = LocalDate.now(ZoneId.of(inventoryProperties.getBusinessTimezone()));
        LocalDate expiringCutoff = today.plusDays(inventoryProperties.getExpiringSoonDays());

        List<InventorySummaryDto> summaries = new ArrayList<>();
        for (Product product : page.getContent()) {
            List<InventoryBatch> batches = batchRepository.findByProductIdOrderByExpiryDateAscReceivedDateAsc(product.getId());
            BigDecimal available = BigDecimal.ZERO;
            BigDecimal reserved = BigDecimal.ZERO;
            int activeBatches = 0;
            int expiringSoon = 0;

            for (InventoryBatch b : batches) {
                boolean activeStatus = b.getBatchStatus() == BatchStatus.AVAILABLE
                        || b.getBatchStatus() == BatchStatus.LOW_STOCK;
                boolean notExpired = b.getExpiryDate() == null || !b.getExpiryDate().isBefore(today);
                if (activeStatus && notExpired) {
                    available = available.add(b.getAvailableQuantity());
                    reserved = reserved.add(b.getReservedQuantity());
                    if (b.getSellableQuantity().compareTo(BigDecimal.ZERO) > 0) {
                        activeBatches++;
                        if (b.getExpiryDate() != null && !b.getExpiryDate().isAfter(expiringCutoff)) {
                            expiringSoon++;
                        }
                    }
                }
            }
            BigDecimal sellable = available.subtract(reserved).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
            BigDecimal threshold = product.getLowStockThreshold() != null
                    ? product.getLowStockThreshold()
                    : inventoryProperties.getDefaultLowStockThreshold();
            boolean outOfStock = sellable.compareTo(BigDecimal.ZERO) <= 0;
            boolean lowStock = !outOfStock && sellable.compareTo(threshold) <= 0;

            if ("LOW_STOCK".equalsIgnoreCase(stockFilter) && !lowStock) continue;
            if ("OUT_OF_STOCK".equalsIgnoreCase(stockFilter) && !outOfStock) continue;

            summaries.add(InventorySummaryDto.builder()
                    .productId(product.getId())
                    .productName(product.getName())
                    .sku(product.getSku())
                    .categoryName(product.getCategory().getName())
                    .supplierId(product.getSupplier().getId())
                    .supplierName(product.getSupplier().getSupplierName())
                    .baseUnit(product.getBaseUnit())
                    .inventoryUnit(product.getInventoryUnit())
                    .unitConversionFactor(product.getUnitConversionFactor())
                    .basePrice(product.getBasePrice())
                    .lowStockThreshold(threshold)
                    .availableStock(available.setScale(3, RoundingMode.HALF_UP))
                    .reservedStock(reserved.setScale(3, RoundingMode.HALF_UP))
                    .sellableStock(sellable)
                    .activeBatchCount(activeBatches)
                    .expiringSoonBatchCount(expiringSoon)
                    .lowStock(lowStock)
                    .outOfStock(outOfStock)
                    .productStatus(product.getProductStatus())
                    .build());
        }

        return PagedResponse.fromPage(new PageImpl<>(summaries, pageable,
                StringUtils.hasText(stockFilter) ? summaries.size() : page.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public Page<InventoryBatchDto> searchBatches(
            Long supplierId,
            Long productId,
            BatchStatus batchStatus,
            String search,
            boolean includeCost,
            Pageable pageable
    ) {
        String cleanSearch = StringUtils.hasText(search) ? search.trim() : null;
        return batchRepository.searchBatches(supplierId, productId, batchStatus, cleanSearch, pageable)
                .map(b -> toBatchDto(b, includeCost));
    }

    @Transactional(readOnly = true)
    public List<InventoryBatchDto> getExpiringSoonBatches(Long supplierId, Integer days, boolean includeCost) {
        int lookahead = days != null && days >= 0 ? days : inventoryProperties.getExpiringSoonDays();
        LocalDate today = LocalDate.now(ZoneId.of(inventoryProperties.getBusinessTimezone()));
        return batchRepository.findExpiringSoonForSupplier(supplierId, today, today.plusDays(lookahead))
                .stream()
                .map(b -> toBatchDto(b, includeCost))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovementDto> searchMovements(
            Long supplierId,
            Long productId,
            Long batchId,
            InventoryMovementType movementType,
            Instant from,
            Instant to,
            Pageable pageable
    ) {
        return movementRepository.searchMovements(supplierId, productId, batchId, movementType, from, to, pageable)
                .map(this::toMovementDto);
    }

    @Override
    @Transactional
    public List<AllocatedBatch> reserveStockFefo(
            Long productId,
            BigDecimal quantity,
            String referenceType,
            Long referenceId,
            Long performedByUserId
    ) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Reservation quantity must be positive");
        }
        LocalDate today = LocalDate.now(ZoneId.of(inventoryProperties.getBusinessTimezone()));
        List<InventoryBatch> candidates = batchRepository.findEligibleFefoBatchesForUpdate(productId, today);
        BigDecimal remaining = quantity.setScale(3, RoundingMode.HALF_UP);
        List<AllocatedBatch> allocations = new ArrayList<>();
        User actor = performedByUserId != null ? userRepository.findById(performedByUserId).orElse(null) : null;
        BigDecimal runningBefore = calculateCurrentSellable(productId);

        for (InventoryBatch locked : candidates) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
            BigDecimal sellable = locked.getSellableQuantity();
            if (sellable.compareTo(BigDecimal.ZERO) <= 0) continue;

            BigDecimal take = sellable.min(remaining).setScale(3, RoundingMode.HALF_UP);
            locked.setReservedQuantity(locked.getReservedQuantity().add(take).setScale(3, RoundingMode.HALF_UP));
            batchRepository.save(locked);

            BigDecimal runningAfter = runningBefore.subtract(take).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
            InventoryMovement mv = new InventoryMovement();
            mv.setProduct(locked.getProduct());
            mv.setInventoryBatch(locked);
            mv.setMovementType(InventoryMovementType.RESERVATION);
            mv.setQuantity(take);
            mv.setStockBefore(runningBefore);
            mv.setStockAfter(runningAfter);
            mv.setReferenceType(referenceType);
            mv.setReferenceId(referenceId);
            mv.setReason("FEFO stock reservation");
            mv.setPerformedBy(actor);
            movementRepository.save(mv);

            runningBefore = runningAfter;
            remaining = remaining.subtract(take);
            allocations.add(new AllocatedBatch(locked.getId(), locked.getBatchNumber(), take));
        }

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            throw new BadRequestException("Insufficient sellable stock available to reserve " + quantity);
        }
        return allocations;
    }

    @Override
    @Transactional
    public void releaseReservation(
            Long batchId,
            BigDecimal quantity,
            String referenceType,
            Long referenceId,
            Long performedByUserId
    ) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Release quantity must be positive");
        }
        InventoryBatch locked = batchRepository.findByIdForUpdate(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));
        BigDecimal qty = quantity.setScale(3, RoundingMode.HALF_UP);
        if (qty.compareTo(locked.getReservedQuantity()) > 0) {
            throw new BadRequestException("Cannot release more stock than currently reserved");
        }

        BigDecimal before = calculateCurrentSellable(locked.getProduct().getId());
        locked.setReservedQuantity(locked.getReservedQuantity().subtract(qty).setScale(3, RoundingMode.HALF_UP));
        batchRepository.save(locked);
        BigDecimal after = before.add(qty).setScale(3, RoundingMode.HALF_UP);

        User actor = performedByUserId != null ? userRepository.findById(performedByUserId).orElse(null) : null;
        InventoryMovement mv = new InventoryMovement();
        mv.setProduct(locked.getProduct());
        mv.setInventoryBatch(locked);
        mv.setMovementType(InventoryMovementType.RESERVATION_RELEASE);
        mv.setQuantity(qty);
        mv.setStockBefore(before);
        mv.setStockAfter(after);
        mv.setReferenceType(referenceType);
        mv.setReferenceId(referenceId);
        mv.setReason("Reservation released");
        mv.setPerformedBy(actor);
        movementRepository.save(mv);
    }

    @Override
    @Transactional
    public void consumeReservedStock(
            Long batchId,
            BigDecimal quantity,
            String referenceType,
            Long referenceId,
            Long performedByUserId
    ) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Consume quantity must be positive");
        }
        InventoryBatch locked = batchRepository.findByIdForUpdate(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));
        BigDecimal qty = quantity.setScale(3, RoundingMode.HALF_UP);
        if (qty.compareTo(locked.getReservedQuantity()) > 0 || qty.compareTo(locked.getAvailableQuantity()) > 0) {
            throw new BadRequestException("Cannot consume more reserved stock than allocated on batch " + locked.getBatchNumber());
        }

        BigDecimal physicalBefore = locked.getAvailableQuantity();
        BigDecimal physicalAfter = physicalBefore.subtract(qty).setScale(3, RoundingMode.HALF_UP);
        locked.setReservedQuantity(locked.getReservedQuantity().subtract(qty).setScale(3, RoundingMode.HALF_UP));
        locked.setAvailableQuantity(physicalAfter);
        refreshBatchStatusFromQuantities(locked, locked.getProduct().getLowStockThreshold());
        batchRepository.save(locked);

        User actor = performedByUserId != null ? userRepository.findById(performedByUserId).orElse(null) : null;
        InventoryMovement mv = new InventoryMovement();
        mv.setProduct(locked.getProduct());
        mv.setInventoryBatch(locked);
        mv.setMovementType(InventoryMovementType.STOCK_OUT);
        mv.setQuantity(qty);
        mv.setStockBefore(physicalBefore);
        mv.setStockAfter(physicalAfter);
        mv.setReferenceType(referenceType);
        mv.setReferenceId(referenceId);
        mv.setReason("Order dispatched stock-out from reserved batch");
        mv.setPerformedBy(actor);
        movementRepository.save(mv);
    }

    public BigDecimal calculateCurrentSellable(Long productId) {
        LocalDate today = LocalDate.now(ZoneId.of(inventoryProperties.getBusinessTimezone()));
        BigDecimal total = batchRepository.calculateSellableStock(productId, today);
        return total != null ? total.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
    }

    public void refreshBatchStatusFromQuantities(InventoryBatch batch, BigDecimal productThreshold) {
        if (batch.getBatchStatus() == BatchStatus.EXPIRED
                || batch.getBatchStatus() == BatchStatus.REJECTED
                || batch.getBatchStatus() == BatchStatus.QUARANTINED) {
            return;
        }
        BigDecimal sellable = batch.getSellableQuantity();
        if (batch.getAvailableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            batch.setBatchStatus(BatchStatus.DEPLETED);
        } else if (productThreshold != null && sellable.compareTo(productThreshold) <= 0 && sellable.compareTo(BigDecimal.ZERO) > 0) {
            batch.setBatchStatus(BatchStatus.AVAILABLE);
        } else {
            batch.setBatchStatus(BatchStatus.AVAILABLE);
        }
    }

    private String resolveBatchNumber(Product product, String provided, LocalDate date) {
        if (StringUtils.hasText(provided)) {
            return provided.trim().toUpperCase();
        }
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "B-" + product.getId() + "-" + BATCH_DATE_FMT.format(date) + "-" + suffix;
    }

    public InventoryBatchDto toBatchDto(InventoryBatch b, boolean includeCost) {
        return InventoryBatchDto.builder()
                .id(b.getId())
                .productId(b.getProduct().getId())
                .productName(b.getProduct().getName())
                .productSku(b.getProduct().getSku())
                .supplierId(b.getSupplier() != null ? b.getSupplier().getId() : b.getProduct().getSupplier().getId())
                .supplierName(b.getSupplier() != null ? b.getSupplier().getSupplierName() : b.getProduct().getSupplier().getSupplierName())
                .batchNumber(b.getBatchNumber())
                .unitOfMeasure(b.getUnitOfMeasure())
                .receivedQuantity(b.getReceivedQuantity())
                .availableQuantity(b.getAvailableQuantity())
                .reservedQuantity(b.getReservedQuantity())
                .sellableQuantity(b.getSellableQuantity())
                .damagedQuantity(b.getDamagedQuantity())
                .purchasePrice(includeCost ? b.getPurchasePrice() : null)
                .harvestDate(b.getHarvestDate())
                .receivedDate(b.getReceivedDate())
                .expiryDate(b.getExpiryDate())
                .qualityGrade(b.getQualityGrade())
                .freshnessLevel(b.getFreshnessLevel())
                .storageLocation(b.getStorageLocation())
                .batchStatus(b.getBatchStatus())
                .inspectionNotes(b.getInspectionNotes())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt())
                .build();
    }

    public InventoryMovementDto toMovementDto(InventoryMovement m) {
        return InventoryMovementDto.builder()
                .id(m.getId())
                .productId(m.getInventoryBatch().getProduct().getId())
                .productName(m.getInventoryBatch().getProduct().getName())
                .productSku(m.getInventoryBatch().getProduct().getSku())
                .batchId(m.getInventoryBatch().getId())
                .batchNumber(m.getInventoryBatch().getBatchNumber())
                .movementType(m.getMovementType())
                .quantity(m.getQuantity())
                .unit(m.getInventoryBatch().getUnitOfMeasure())
                .stockBefore(m.getStockBefore())
                .stockAfter(m.getStockAfter())
                .referenceType(m.getReferenceType())
                .referenceId(m.getReferenceId())
                .reason(m.getReason())
                .remarks(m.getRemarks())
                .performedByName(m.getPerformedBy() != null ? m.getPerformedBy().getFullName() : "System")
                .createdAt(m.getCreatedAt())
                .build();
    }
}
