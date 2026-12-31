# Bulk Quotation Management (`AWM-QT-YYYYMMDD-000001`)

- **Controller**: `QuotationController` (`/api/v1/quotations/**` and `/api/v1/admin/quotations/**`).
- **Service**: `QuotationService` + `CheckoutService.placeOrderFromQuotation`.
- **Workflow**:
  - Customer submits bulk RFQ (`REQUESTED`, `v1`).
  - Admin responds (`QUOTED`, monotonically advancing `currentVersion` and storing `QuotationVersion` snapshots) or revises after `REVISION_REQUESTED`.
  - Stale quotes past `validUntil` automatically expire via `@Scheduled` `expireStaleQuotations()`.
  - Customer accepts (`ACCEPTED`) and converts once into an authoritative `Order` (`CONVERTED_TO_ORDER`) with server-verified FEFO stock reservation and negotiated prices. Duplicate conversion raises `DuplicateResourceException` (`409 Conflict`).
- **Security**: Customers can only access, accept, reject, request revision, or convert their own quotations.
