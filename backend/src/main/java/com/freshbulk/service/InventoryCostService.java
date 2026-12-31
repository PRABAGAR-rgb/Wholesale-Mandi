package com.freshbulk.service;

import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.InventoryCostRecord;
import com.freshbulk.entity.Order;
import com.freshbulk.entity.OrderItem;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.WastageRecord;
import com.freshbulk.enums.InventoryCostRecordType;
import com.freshbulk.repository.InventoryCostRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Tracks historical batch landed costs, Cost of Goods Sold (COGS), wastage losses,
 * and return cost adjustments without overwriting past financial snapshots.
 */
@Service
@RequiredArgsConstructor
public class InventoryCostService {

    private final InventoryCostRecordRepository costRecordRepository;

    @Transactional
    public InventoryCostRecord recordBatchReceiptCost(
            InventoryBatch batch,
            BigDecimal acceptedQuantity,
            BigDecimal landedUnitCost
    ) {
        BigDecimal qty = acceptedQuantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal unitCost = landedUnitCost.setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
        return saveRecord(batch, batch.getProduct(), null, null, null, null, null,
                InventoryCostRecordType.BATCH_RECEIPT, qty, unitCost, total);
    }

    @Transactional
    public BigDecimal recordCogsConsumption(
            InventoryBatch batch,
            Order order,
            OrderItem orderItem,
            BigDecimal consumedQuantity
    ) {
        BigDecimal qty = consumedQuantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal unitCost = resolveEffectiveBatchUnitCost(batch);
        BigDecimal total = qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
        saveRecord(batch, batch.getProduct(), order, orderItem, null, null, null,
                InventoryCostRecordType.COGS_CONSUMPTION, qty, unitCost, total);
        return total;
    }

    @Transactional
    public InventoryCostRecord recordWastageLoss(WastageRecord wastage) {
        InventoryBatch batch = wastage.getInventoryBatch();
        BigDecimal unitCost = resolveEffectiveBatchUnitCost(batch);
        BigDecimal qty = wastage.getWastedQuantity().setScale(3, RoundingMode.HALF_UP);
        BigDecimal total = qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
        return saveRecord(batch, wastage.getProduct(), null, null, wastage, null, null,
                InventoryCostRecordType.WASTAGE_LOSS, qty, unitCost, total);
    }

    @Transactional
    public InventoryCostRecord recordCustomerReturnRestore(
            InventoryBatch batch,
            Product product,
            Order order,
            OrderItem orderItem,
            Long customerReturnId,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {
        BigDecimal qty = quantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal uc = unitCost.setScale(2, RoundingMode.HALF_UP);
        return saveRecord(batch, product, order, orderItem, null, customerReturnId, null,
                InventoryCostRecordType.CUSTOMER_RETURN_RESTORE, qty, uc, qty.multiply(uc).setScale(2, RoundingMode.HALF_UP));
    }

    @Transactional
    public InventoryCostRecord recordCustomerReturnLoss(
            Product product,
            Order order,
            OrderItem orderItem,
            Long customerReturnId,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {
        BigDecimal qty = quantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal uc = unitCost.setScale(2, RoundingMode.HALF_UP);
        return saveRecord(null, product, order, orderItem, null, customerReturnId, null,
                InventoryCostRecordType.CUSTOMER_RETURN_LOSS, qty, uc, qty.multiply(uc).setScale(2, RoundingMode.HALF_UP));
    }

    @Transactional
    public InventoryCostRecord recordPurchaseReturnReduction(
            InventoryBatch batch,
            Product product,
            Long purchaseReturnId,
            BigDecimal quantity,
            BigDecimal unitCost
    ) {
        BigDecimal qty = quantity.setScale(3, RoundingMode.HALF_UP);
        BigDecimal uc = unitCost.setScale(2, RoundingMode.HALF_UP);
        return saveRecord(batch, product, null, null, null, null, purchaseReturnId,
                InventoryCostRecordType.PURCHASE_RETURN_REDUCTION, qty, uc, qty.multiply(uc).setScale(2, RoundingMode.HALF_UP));
    }

    public BigDecimal resolveEffectiveBatchUnitCost(InventoryBatch batch) {
        if (batch == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (batch.getLandedUnitCost() != null && batch.getLandedUnitCost().compareTo(BigDecimal.ZERO) > 0) {
            return batch.getLandedUnitCost().setScale(2, RoundingMode.HALF_UP);
        }
        return batch.getPurchasePrice() != null
                ? batch.getPurchasePrice().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private InventoryCostRecord saveRecord(
            InventoryBatch batch,
            Product product,
            Order order,
            OrderItem orderItem,
            WastageRecord wastage,
            Long customerReturnId,
            Long purchaseReturnId,
            InventoryCostRecordType type,
            BigDecimal qty,
            BigDecimal unitCost,
            BigDecimal totalCost
    ) {
        InventoryCostRecord rec = new InventoryCostRecord();
        rec.setInventoryBatch(batch);
        rec.setProduct(product);
        rec.setOrder(order);
        rec.setOrderItem(orderItem);
        rec.setWastageRecord(wastage);
        rec.setCustomerReturnId(customerReturnId);
        rec.setPurchaseReturnId(purchaseReturnId);
        rec.setRecordType(type);
        rec.setQuantity(qty);
        rec.setUnitCost(unitCost);
        rec.setTotalCost(totalCost);
        rec.setRecordedAt(Instant.now());
        return costRecordRepository.save(rec);
    }
}
