# Stock Wastage Management & Approval Workflow

- **Service & Controller**: `WastageService` + `InventoryController` (`/api/v1/admin/inventory/wastage/**`, `/api/v1/supplier/inventory/wastage/**`).
- **Policy (`business_settings.wastageApprovalRequired`)**:
  - When enabled, supplier-submitted wastage records start in `PENDING_APPROVAL` without deducting sellable inventory until an authorized admin approves (`POST /api/v1/admin/inventory/wastage/{id}/approve`) or rejects (`/reject`).
  - Admin-recorded wastage or auto-approved records deduct batch `availableQuantity` immediately inside a pessimistic lock (`findByIdForUpdate`), create `InventoryMovement` (`WASTAGE`), and log `InventoryCostRecord` (`WASTAGE_LOSS`).
- **Protection**: Rejects negative stock (`wastedQuantity > sellableQuantity`) and blocks duplicate wastage entries on already-expired batches (`expiredProcessedAt != null`).
