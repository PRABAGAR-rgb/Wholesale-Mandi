# Wholesale Checkout & COD Order Placement Workflow

## Multi-Step Flow
1. **Fulfillment Selection & Serviceability (`Step 1`):**
   - Customers select `STANDARD`, `SCHEDULED`, or `SELF_PICKUP`.
   - Delivery orders require a customer-owned saved `Address` with a valid 6-digit Indian PIN code (`^[1-9][0-9]{5}$`) matched against active `delivery_zones`.
   - Zone minimum order amount, base delivery charge, and free-delivery thresholds are evaluated on the backend. `SELF_PICKUP` always sets `deliveryCharge = 0.00`.
2. **Schedule & Payment (`Step 2`):**
   - `SCHEDULED` orders enforce date bounds in `Asia/Kolkata` (`earliestDeliveryDate` respecting same-day cutoff hour up to `maxScheduledDaysAhead`) and remaining daily capacity on active `delivery_slots`.
   - Only `CASH_ON_DELIVERY` is enabled in Phase 6; unsupported payment methods are explicitly rejected with `400 Bad Request`.
3. **Server Quote Verification (`Step 3`):**
   - `POST /api/v1/checkout/quote` persists a 15-minute `CheckoutQuote` (`QT-...`) with a deterministic SHA-256 `quote_hash` covering line items, unit prices, tax, delivery fee, slot, and address.
4. **Idempotent Order Placement (`POST /api/v1/orders`):**
   - Requires both `quoteToken` and a client-generated `idempotencyKey`.
   - `OrderIdempotencyKey` (`uk_order_idempotency_user_key`) returns the existing order if replayed with identical payload (`request_hash`), and rejects conflicting reuse (`409 Conflict`).
   - Recalculates live pricing and stock right before order creation; if anything drifted (`!liveQuoteHash.equals(quote.getQuoteHash())`), supersedes the stale quote and asks the buyer to refresh.
   - Allocates a concurrency-safe daily order number (`AWM-YYYYMMDD-000001` via `OrderNumberService`), persists `orders`, supplier-grouped `order_fulfillments`, `order_items`, `payments` (`CASH_ON_DELIVERY`, `PENDING`), `inventory_reservations`, and `order_status_history`, then converts the active cart and queues transactional outbox emails & in-app notifications.
