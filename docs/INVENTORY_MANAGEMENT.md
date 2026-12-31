# Wholesale Inventory, Batch, Expiry & Wastage Architecture

## 1. Stock Calculation & Concurrency
- **Available vs. Sellable:** `sellableQuantity = availableQuantity - reservedQuantity` (never stored redundantly on `products`).
- **Negative Stock Prevention:** Every batch adjustment, wastage deduction, and FEFO reservation locks the target batch via `findByIdForUpdate` and rejects deductions below `reservedQuantity` or `0.000`.
- **Unit Integrity:** Reports group metrics per `ProductUnit` (`stockByUnit`) so kilograms, bags, crates, and pieces are never summed into an invalid combined number.

## 2. FEFO / FIFO Batch Allocation
Implemented in [InventoryManagementService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/InventoryManagementService.java) (`InventoryReservationService`):
- Batches with non-null `expiryDate >= today` allocate first in ascending `expiryDate` order (FEFO), followed by non-expiring batches ordered by `receivedDate` (FIFO).

## 3. Immutable Stock Movements, Alerts, Expiry & Wastage
- **Ledger ([InventoryMovement.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/entity/InventoryMovement.java)):** Append-only entries capturing `product_id`, `inventory_batch_id`, `movement_type`, `quantity`, `stock_before`, `stock_after`, `reason`, `remarks`, `performed_by`, and UTC timestamp.
- **Alerts ([InventoryAlertService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/InventoryAlertService.java)):** Tracks `LOW_STOCK`, `OUT_OF_STOCK`, `EXPIRING_SOON`, and `EXPIRED` with state-transition deduplication, email cooldown protection, and automatic resolution when replenished above `lowStockThreshold`.
- **Expiry Sweep ([InventoryExpiryScheduler.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/scheduler/InventoryExpiryScheduler.java) / [InventoryExpiryService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/InventoryExpiryService.java)):** Runs on `Asia/Kolkata` timezone; processes batches with `expiryDate < today` and `expiredProcessedAt IS NULL` once only.
- **Wastage ([WastageService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/WastageService.java)):** Rejects wastage entries on already-expired batches to avoid double-counting.
