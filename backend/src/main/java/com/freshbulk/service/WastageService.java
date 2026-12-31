package com.freshbulk.service;

import com.freshbulk.config.InventoryProperties;
import com.freshbulk.dto.inventory.WastageRecordDto;
import com.freshbulk.dto.inventory.WastageRecordRequest;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.User;
import com.freshbulk.entity.WastageRecord;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.WastageApprovalStatus;
import com.freshbulk.enums.WastageReason;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.WastageRecordRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

/**
 * Records vegetable damage, spoilage, and wastage transactionally without double-counting expired lots.
 */
@Service
@RequiredArgsConstructor
public class WastageService {

    private final WastageRecordRepository wastageRecordRepository;
    private final InventoryBatchRepository batchRepository;
    private final InventoryMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final InventoryManagementService inventoryManagementService;
    private final InventoryAlertService alertService;
    private final CatalogAuditService catalogAuditService;
    private final InventoryProperties inventoryProperties;
    private final BusinessSettingsService settingsService;
    private final InventoryCostService inventoryCostService;
    private final NotificationService notificationService;

    @Transactional
    public WastageRecordDto recordWastage(
            WastageRecordRequest req,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        InventoryBatch batch = batchRepository.findByIdForUpdate(req.getBatchId())
                .orElseThrow(() -> new ResourceNotFoundException("Inventory batch not found: " + req.getBatchId()));
        Product product = batch.getProduct();

        if (requiredSupplierId != null && !product.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ForbiddenActionException("You can only record wastage for your own inventory");
        }
        if (batch.getBatchStatus() == BatchStatus.EXPIRED || batch.getExpiredProcessedAt() != null) {
            throw new BadRequestException("This batch has already been processed as expired; cannot double-count wastage");
        }

        BigDecimal wastedQty = req.getWastedQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal sellableBefore = batch.getSellableQuantity();
        if (wastedQty.compareTo(sellableBefore) > 0) {
            throw new BadRequestException(
                    "Wastage quantity (" + wastedQty + ") exceeds sellable batch stock (" + sellableBefore + ")");
        }

        BigDecimal unitCost = inventoryCostService.resolveEffectiveBatchUnitCost(batch);
        BigDecimal costImpact = wastedQty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
        LocalDate wastageDate = req.getWastageDate() != null
                ? req.getWastageDate()
                : LocalDate.now(settingsService.getConfiguredZone());
        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
        boolean approvalRequired = settingsService.getOrInitializeSettings().isWastageApprovalRequired()
                && requiredSupplierId != null;

        WastageRecord record = new WastageRecord();
        record.setProduct(product);
        record.setInventoryBatch(batch);
        record.setSupplier(batch.getSupplier() != null ? batch.getSupplier() : product.getSupplier());
        record.setWastedQuantity(wastedQty);
        record.setUnit(batch.getUnitOfMeasure());
        record.setReason(req.getReason());
        record.setDescription(StringUtils.hasText(req.getDescription()) ? req.getDescription().trim() : null);
        record.setWastageDate(wastageDate);
        record.setUnitCost(unitCost);
        record.setEstimatedCostImpact(costImpact);
        record.setRecordedBy(actor);
        record.setApprovalStatus(approvalRequired ? WastageApprovalStatus.PENDING_APPROVAL : WastageApprovalStatus.APPROVED);

        if (!approvalRequired) {
            record.setApprovedBy(actor);
            record.setApprovedAt(java.time.Instant.now());
            WastageRecord saved = wastageRecordRepository.save(record);
            applyApprovedWastageStockReduction(saved, actorUserId, httpRequest);
            return toDto(saved, true);
        }

        WastageRecord pending = wastageRecordRepository.save(record);
        notificationService.notifyAdmins(
                "Wastage Approval Needed: " + product.getName(),
                "Wastage of " + wastedQty + " " + batch.getUnitOfMeasure() + " recorded for approval (Est. loss INR " + costImpact + ").",
                NotificationType.WASTAGE_UPDATE,
                "WASTAGE_RECORD",
                pending.getId()
        );
        return toDto(pending, true);
    }

    @Transactional
    public WastageRecordDto approveWastage(Long wastageId, String notes, Long approverId, HttpServletRequest httpRequest) {
        WastageRecord record = wastageRecordRepository.findByIdForUpdate(wastageId)
                .orElseThrow(() -> new ResourceNotFoundException("Wastage record not found: " + wastageId));
        if (record.getApprovalStatus() == WastageApprovalStatus.APPROVED) {
            throw new BadRequestException("Wastage record is already approved; cannot reduce stock twice");
        }
        if (record.getApprovalStatus() != WastageApprovalStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only PENDING_APPROVAL wastage can be approved");
        }
        User approver = userRepository.findById(approverId).orElse(null);
        record.setApprovalStatus(WastageApprovalStatus.APPROVED);
        record.setApprovedBy(approver);
        record.setApprovedAt(java.time.Instant.now());
        if (StringUtils.hasText(notes)) record.setApprovalNotes(notes.trim());
        record = wastageRecordRepository.save(record);
        applyApprovedWastageStockReduction(record, approverId, httpRequest);
        return toDto(record, true);
    }

    @Transactional
    public WastageRecordDto rejectWastage(Long wastageId, String notes, Long approverId) {
        WastageRecord record = wastageRecordRepository.findByIdForUpdate(wastageId)
                .orElseThrow(() -> new ResourceNotFoundException("Wastage record not found: " + wastageId));
        if (record.getApprovalStatus() != WastageApprovalStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only PENDING_APPROVAL wastage can be rejected");
        }
        User approver = userRepository.findById(approverId).orElse(null);
        record.setApprovalStatus(WastageApprovalStatus.REJECTED);
        record.setApprovedBy(approver);
        record.setApprovedAt(java.time.Instant.now());
        record.setApprovalNotes(StringUtils.hasText(notes) ? notes.trim() : "Rejected");
        return toDto(wastageRecordRepository.save(record), true);
    }

    private void applyApprovedWastageStockReduction(WastageRecord record, Long actorUserId, HttpServletRequest httpRequest) {
        if (record.getInventoryMovement() != null) {
            return; // prevent double deduction
        }
        InventoryBatch batch = batchRepository.findByIdForUpdate(record.getInventoryBatch().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Inventory batch not found"));
        Product product = batch.getProduct();
        BigDecimal wastedQty = record.getWastedQuantity();
        if (wastedQty.compareTo(batch.getSellableQuantity()) > 0) {
            throw new BadRequestException("Wastage quantity exceeds current sellable stock; cannot reduce below reserved quantity");
        }
        BigDecimal productBefore = inventoryManagementService.calculateCurrentSellable(product.getId());
        BigDecimal newAvailable = batch.getAvailableQuantity().subtract(wastedQty).setScale(3, RoundingMode.HALF_UP);
        batch.setAvailableQuantity(newAvailable);
        batch.setDamagedQuantity(batch.getDamagedQuantity().add(wastedQty).setScale(3, RoundingMode.HALF_UP));
        if (newAvailable.compareTo(BigDecimal.ZERO) == 0) {
            batch.setBatchStatus(record.getReason() == WastageReason.DAMAGED
                    || record.getReason() == WastageReason.TRANSPORT_DAMAGE
                    || record.getReason() == WastageReason.STORAGE_DAMAGE
                    ? BatchStatus.DAMAGED
                    : BatchStatus.DEPLETED);
        }
        InventoryBatch savedBatch = batchRepository.save(batch);

        BigDecimal productAfter = productBefore.subtract(wastedQty).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
        User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : record.getRecordedBy();

        InventoryMovement movement = new InventoryMovement();
        movement.setProduct(product);
        movement.setInventoryBatch(savedBatch);
        movement.setMovementType(record.getReason() == WastageReason.EXPIRED
                ? InventoryMovementType.EXPIRY
                : (record.getReason() == WastageReason.DAMAGED ? InventoryMovementType.DAMAGE : InventoryMovementType.WASTAGE));
        movement.setQuantity(wastedQty);
        movement.setStockBefore(productBefore);
        movement.setStockAfter(productAfter);
        movement.setReferenceType("WASTAGE");
        movement.setReferenceId(record.getId());
        movement.setReason("Wastage: " + record.getReason().name());
        movement.setRemarks(record.getDescription());
        movement.setPerformedBy(actor);
        InventoryMovement savedMovement = movementRepository.save(movement);

        record.setInventoryMovement(savedMovement);
        wastageRecordRepository.save(record);

        inventoryCostService.recordWastageLoss(record);
        alertService.evaluateProductStockAlerts(product, productAfter, actorUserId);

        catalogAuditService.record(
                actorUserId,
                "WASTAGE_RECORDED",
                "WASTAGE_RECORD",
                record.getId(),
                Map.of("productStock", productBefore),
                Map.of("wastedQty", wastedQty, "reason", record.getReason().name(), "costImpact", record.getEstimatedCostImpact(), "productStock", productAfter),
                record.getDescription(),
                httpRequest
        );
    }

    @Transactional(readOnly = true)
    public Page<WastageRecordDto> searchWastage(
            Long supplierId,
            Long productId,
            WastageReason reason,
            LocalDate fromDate,
            LocalDate toDate,
            boolean includeCost,
            Pageable pageable
    ) {
        return wastageRecordRepository.searchWastage(supplierId, productId, reason, fromDate, toDate, pageable)
                .map(w -> toDto(w, includeCost));
    }

    private WastageRecordDto toDto(WastageRecord w, boolean includeCost) {
        return WastageRecordDto.builder()
                .id(w.getId())
                .productId(w.getProduct().getId())
                .productName(w.getProduct().getName())
                .productSku(w.getProduct().getSku())
                .batchId(w.getInventoryBatch().getId())
                .batchNumber(w.getInventoryBatch().getBatchNumber())
                .supplierId(w.getSupplier().getId())
                .supplierName(w.getSupplier().getSupplierName())
                .wastedQuantity(w.getWastedQuantity())
                .unit(w.getUnit())
                .reason(w.getReason())
                .description(w.getDescription())
                .wastageDate(w.getWastageDate())
                .estimatedCostImpact(includeCost ? w.getEstimatedCostImpact() : null)
                .approvalStatus(w.getApprovalStatus())
                .unitCost(includeCost ? w.getUnitCost() : null)
                .approvedByName(w.getApprovedBy() != null ? w.getApprovedBy().getFullName() : null)
                .approvedAt(w.getApprovedAt())
                .approvalNotes(w.getApprovalNotes())
                .recordedByName(w.getRecordedBy() != null ? w.getRecordedBy().getFullName() : "System")
                .createdAt(w.getCreatedAt())
                .build();
    }
}
