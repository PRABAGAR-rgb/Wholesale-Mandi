# Order & Checkout Security Model

## Zero-Trust Pricing & Ownership
- Backend recalculates unit prices (via Phase 5 `BulkPricing`), discounts, product `tax_rate`, delivery zone charges, MOQ/increment rules, and sellable stock on every cart read, checkout quote, order submission, and reorder — frontend totals are never trusted.
- Every customer cart, address, quote, order detail, cancellation, and reorder endpoint derives `userId` from `SecurityUtils.getCurrentUserId()` (bound to a validated active multi-tab `AuthSession`), never from client-supplied user IDs.

## Method & Endpoint RBAC
- Protected via both URL rules in `SecurityConfig.java` and method-level `@PreAuthorize` checks using granular `PERM_*` authorities:
  - Customer: `PERM_MANAGE_OWN_CART`, `PERM_PLACE_ORDERS`, `PERM_VIEW_OWN_ORDERS`, `PERM_CANCEL_OWN_ORDERS`
  - Approved Supplier: `ROLE_SUPPLIER_APPROVED` + `PERM_MANAGE_OWN_SUPPLIER_ORDERS` + `supplier_id` ownership verification
  - Admin / Super Admin: `PERM_MANAGE_ORDERS`, `PERM_MANAGE_DELIVERY_ZONES`, `PERM_VIEW_ORDER_REPORTS`

## Idempotency, Concurrency & Multi-Tab Isolation
- Duplicate submissions are prevented via `(user_id, idempotency_key)` uniqueness and payload SHA-256 hash verification (`order_idempotency_keys`).
- Concurrent inventory allocation uses database row locks (`PESSIMISTIC_WRITE`) in FEFO order.
- Per-tab `sessionStorage` auth state (`tabSession.js`) isolates Customer, Admin, and Supplier sessions across simultaneous browser tabs, with Customer carts strictly backed by MySQL rather than cross-tab shared credentials.
