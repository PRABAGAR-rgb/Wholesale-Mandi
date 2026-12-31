# Customer & Supplier Return Management (`ReturnService`)

## Customer Returns (`AWM-CR-YYYYMMDD-000001`)
- Eligible only for `DELIVERED` orders within `business_settings.returnWindowHours` (cannot exceed delivered quantities across partial/cumulative returns).
- **Workflow**: `REQUESTED` → `APPROVED` (or `REJECTED`) → `COMPLETED` via `POST /api/v1/admin/returns/customers/{id}/inspect`.
- **Inspection Dispositions**:
  - `SELLABLE`: Restores quantity to a new/restored `InventoryBatch` at historical cost, creates `InventoryMovement` (`RETURN_RESTOCK`), and reverses COGS (`CUSTOMER_RETURN_RESTORE`).
  - `DAMAGED`, `QUARANTINED`, `DISCARDED`: Records `DAMAGED_RETURN` loss without restoring sellable stock.
  - Posts `RETURN_CREDIT` onto `CustomerLedgerService` upon inspection completion.

## Supplier Purchase Returns (`AWM-PR-YYYYMMDD-000001`)
- Triggered against a `PurchaseOrder` / `GoodsReceipt` item (`createPurchaseReturn`).
- When `previouslyAccepted = true`, deducts available batch quantity (blocking negative stock) and creates `PURCHASE_RETURN` stock movement; when completing (`completePurchaseReturn`), posts `PURCHASE_RETURN` credit onto `SupplierLedgerService` cleanly once.
