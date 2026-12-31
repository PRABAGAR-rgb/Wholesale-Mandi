# FEFO Inventory Reservation, Dispatch Consumption & Release

## Reservation on Order Placement
- Upon checkout (`POST /api/v1/orders`), `InventoryManagementService.reserveStockFefo` executes `InventoryBatchRepository.findEligibleFefoBatchesForUpdate(productId, todayIst)` using `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`).
- Batches are allocated in First-Expired-First-Out order (earliest `expiry_date`, then `received_date`).
- Concurrent buyers competing for the remaining stock serialize cleanly at the database row lock; if insufficient sellable stock (`available_quantity - reserved_quantity`) remains, the transaction rolls back with `400 Bad Request` — preventing overselling and negative inventory.
- Exact batch-to-order-item allocations are tracked in `inventory_reservations` and `inventory_reservation_items`, and `RESERVATION` movements are appended to `inventory_movements`.

## Single Physical Stock Deduction on Dispatch
- Reserving on `PLACED` increments `reserved_quantity` without decrementing physical `available_quantity`.
- Transitioning an order or supplier fulfillment to `DISPATCHED` triggers `consumeReservedStock(...)`, which reduces both `reserved_quantity` and `available_quantity` once per `InventoryReservationItem` (guarded by `itemStatus == 'RESERVED'`) and records an immutable `STOCK_OUT` ledger row.

## Reservation Expiry Scheduler
- `ReservationExpiryScheduler` periodically inspects unconfirmed `PLACED`/`PENDING` orders whose `inventory_reservations.expires_at <= now` and calls `OrderService.expirePlacedOrder(...)`, marking the order `EXPIRED`, releasing reserved stock back to batches (`RESERVATION_RELEASE`), and notifying the customer.
