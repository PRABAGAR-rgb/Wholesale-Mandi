package com.freshbulk.service;

import com.freshbulk.config.InventoryProperties;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryMovement;
import com.freshbulk.entity.Product;
import com.freshbulk.enums.BatchStatus;
import com.freshbulk.enums.InventoryAlertType;
import com.freshbulk.enums.InventoryMovementType;
import com.freshbulk.repository.InventoryBatchRepository;
import com.freshbulk.repository.InventoryMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Idempotent perishable batch expiry processor and upcoming-expiry notifier.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryExpiryService {

    private final InventoryBatchRepository batchRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryManagementService inventoryManagementService;
    private final InventoryAlertService alertService;
    private final CatalogAuditService catalogAuditService;
    private final InventoryProperties inventoryProperties;

    @Transactional
    public ExpiryRunSummary processExpiryAndAlerts() {
        ZoneId zone = ZoneId.of(inventoryProperties.getBusinessTimezone());
        LocalDate today = LocalDate.now(zone);

        List<InventoryBatch> expiredBatches = batchRepository.findUnprocessedExpiredBatches(today);
        int expiredCount = 0;

        for (InventoryBatch candidate : expiredBatches) {
            InventoryBatch locked = batchRepository.findByIdForUpdate(candidate.getId()).orElse(null);
            if (locked == null || locked.getExpiredProcessedAt() != null
                    || locked.getBatchStatus() == BatchStatus.EXPIRED) {
                continue;
            }
            if (locked.getExpiryDate() == null || !locked.getExpiryDate().isBefore(today)) {
                continue;
            }

            Product product = locked.getProduct();
            BigDecimal productBefore = inventoryManagementService.calculateCurrentSellable(product.getId());
            BigDecimal remainingSellable = locked.getSellableQuantity().max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);

            locked.setBatchStatus(BatchStatus.EXPIRED);
            locked.setExpiredProcessedAt(Instant.now());
            if (remainingSellable.compareTo(BigDecimal.ZERO) > 0) {
                locked.setAvailableQuantity(locked.getReservedQuantity());
            }
            batchRepository.save(locked);

            if (remainingSellable.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal productAfter = inventoryManagementService.calculateCurrentSellable(product.getId());
                InventoryMovement mv = new InventoryMovement();
                mv.setProduct(product);
                mv.setInventoryBatch(locked);
                mv.setMovementType(InventoryMovementType.EXPIRY);
                mv.setQuantity(remainingSellable);
                mv.setStockBefore(productBefore);
                mv.setStockAfter(productAfter);
                mv.setReferenceType("BATCH_EXPIRY");
                mv.setReferenceId(locked.getId());
                mv.setReason("Automated batch expiry removal (" + locked.getExpiryDate() + ")");
                movementRepository.save(mv);

                alertService.evaluateProductStockAlerts(product, productAfter, null);
            }

            alertService.createBatchExpiryAlert(
                    locked,
                    InventoryAlertType.EXPIRED,
                    "Batch " + locked.getBatchNumber() + " of '" + product.getName()
                            + "' expired on " + locked.getExpiryDate() + " (" + remainingSellable + " removed).",
                    true
            );

            catalogAuditService.record(
                    null,
                    "BATCH_EXPIRED",
                    "INVENTORY_BATCH",
                    locked.getId(),
                    Map.of("expiredQty", remainingSellable),
                    Map.of("batchStatus", BatchStatus.EXPIRED.name()),
                    "Automated expiry sweep",
                    null
            );
            expiredCount++;
        }

        LocalDate cutoff = today.plusDays(Math.max(1, inventoryProperties.getExpiringSoonDays()));
        List<InventoryBatch> soonBatches = batchRepository.findUnalertedExpiringBatches(today, cutoff);
        int soonAlertCount = 0;

        for (InventoryBatch soon : soonBatches) {
            InventoryBatch locked = batchRepository.findByIdForUpdate(soon.getId()).orElse(null);
            if (locked == null || locked.getExpiryAlertSentAt() != null) {
                continue;
            }
            locked.setExpiryAlertSentAt(Instant.now());
            batchRepository.save(locked);

            alertService.createBatchExpiryAlert(
                    locked,
                    InventoryAlertType.EXPIRING_SOON,
                    "Batch " + locked.getBatchNumber() + " of '" + locked.getProduct().getName()
                            + "' expires on " + locked.getExpiryDate() + " (" + locked.getSellableQuantity() + " remaining).",
                    true
            );
            soonAlertCount++;
        }

        if (expiredCount > 0 || soonAlertCount > 0) {
            log.info("Inventory expiry check completed: expiredBatches={}, expiringSoonAlerts={}",
                    expiredCount, soonAlertCount);
        }
        return new ExpiryRunSummary(expiredCount, soonAlertCount);
    }

    public record ExpiryRunSummary(int expiredBatchesProcessed, int expiringSoonAlertsCreated) {
    }
}
