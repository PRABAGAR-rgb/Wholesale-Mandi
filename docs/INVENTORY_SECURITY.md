# Inventory & Product Security Architecture

- **Backend RBAC Enforcement:** All endpoints enforce Spring Security role checks (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_SUPPLIER_APPROVED`) combined with fine-grained `PERM_*` authorities (`MANAGE_PRODUCTS`, `MANAGE_CATEGORIES`, `APPROVE_PRODUCTS`, `MANAGE_OWN_PRODUCTS`, `MANAGE_INVENTORY`, `MANAGE_OWN_INVENTORY`, `UPDATE_PRICES`, `UPDATE_OWN_PRICES`, `MANAGE_BULK_PRICING`, `RECORD_WASTAGE`, `VIEW_INVENTORY_REPORTS`, `VIEW_OWN_INVENTORY_REPORTS`).
- **Supplier Ownership Isolation:** Every `/api/v1/supplier/**` handler derives the caller's `SupplierProfile.id` directly from `SecurityUtils.getCurrentUserId()` and verifies `product.getSupplier().getId().equals(requiredSupplierId)` — never trusting client-supplied supplier IDs.
- **Public Confidentiality:** `ProductController` and `ProductSummaryDto`/`ProductDetailDto` expose zero purchase cost (`purchasePrice`), inventory movement remarks, or admin review notes.
- **Upload Security:** `LocalImageStorageService` validates magic bytes (`JPEG`, `PNG`, `WEBP`), rejects path traversal (`..`, slashes), strips EXIF metadata via `ImageIO` re-encoding, enforces 5 MB size and dimension limits, and writes outside compiled `target/` directories.
- **CSV Formula Injection Protection:** `InventoryReportService.csvCell` prefixes values starting with `=`, `+`, `-`, `@`, or `\t` with `'`.
- **Audit Logging:** `CatalogAuditService` records actor ID, resource ID, before/after JSON snapshots, reason, and client IP in `catalog_audit_logs` without storing credentials or tokens.
