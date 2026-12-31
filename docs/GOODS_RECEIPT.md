# Goods Receipt & Proportional Landed Costing (`AWM-GRN-YYYYMMDD-000001`)

- **Controller**: `GoodsReceiptController` (`/api/v1/admin/goods-receipts`) and `SupplierErpController` (`/api/v1/supplier/goods-receipts`).
- **Service**: `GoodsReceiptService`.
- **Validation**:
  - Supports partial and full receipts across `APPROVED`, `SENT_TO_SUPPLIER`, and `PARTIALLY_RECEIVED` POs.
  - Enforces `acceptedQuantity + rejectedQuantity + damagedQuantity == receivedQuantity`.
  - Rejects excess receipts beyond `remainingReceivableQuantity` and enforces unique `idempotencyKey` (`409 Conflict` on replay).
- **Stock & Costing Accounting**:
  - Only `acceptedQuantity` enters `InventoryBatch` + `InventoryMovement` (`STOCK_IN`) + `InventoryCostRecord` (`BATCH_RECEIPT`). Rejected and damaged stock are never added to sellable inventory.
  - Proportional procurement charges are allocated using `(acceptedBaseValue / poSubtotal) * poTotalProcurementCharges` capped at remaining unallocated PO charges (`landedUnitCost = (acceptedLineBase + allocatedCost) / acceptedQuantity`).
  - `SupplierLedgerService.postAcceptedGoodsPayable` recognizes supplier payables strictly for accepted goods value (`acceptedGoodsValue`).
