package com.freshbulk.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Contract for Phase 6 order placement, dispatch stock-out consumption, and cancellation/expiry releases.
 * Uses FEFO (First Expired, First Out) with FIFO fallback for non-expiring lots.
 */
public interface InventoryReservationService {

    List<AllocatedBatch> reserveStockFefo(Long productId, BigDecimal quantity, String referenceType, Long referenceId, Long performedByUserId);

    void releaseReservation(Long batchId, BigDecimal quantity, String referenceType, Long referenceId, Long performedByUserId);

    void consumeReservedStock(Long batchId, BigDecimal quantity, String referenceType, Long referenceId, Long performedByUserId);

    record AllocatedBatch(Long batchId, String batchNumber, BigDecimal allocatedQuantity) {
    }
}
