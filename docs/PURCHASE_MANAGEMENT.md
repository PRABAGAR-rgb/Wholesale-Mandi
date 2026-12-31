# Purchase Management (`AWM-PO-YYYYMMDD-000001`)

- **Controller**: `PurchaseController` (`/api/v1/admin/purchases/**`) and `SupplierErpController` (`/api/v1/supplier/purchase-orders`).
- **Service**: `PurchaseService` using concurrency-safe `ErpNumberService.nextNumber("PO")`.
- **Lifecycle**: `DRAFT` → `PENDING_APPROVAL` → `APPROVED` → `SENT_TO_SUPPLIER` → `PARTIALLY_RECEIVED` / `RECEIVED` (or `REJECTED` / `CANCELLED`).
- **Inventory & Payable Rule**: Creating or approving a Purchase Order never increments sellable `InventoryBatch` stock and never posts a supplier payable. Both occur only when accepted produce is recorded via Goods Receipt (`GRN`).
- **Charges Supported**: Line taxes, `discountAmount`, `transportationCharges`, `loadingCharges`, `unloadingCharges`, and `otherExpenses`, all persisted in `BigDecimal`.
