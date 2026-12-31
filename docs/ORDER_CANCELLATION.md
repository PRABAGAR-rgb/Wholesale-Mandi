# Order Cancellation & Reorder Policy

## Customer Cancellation Before Dispatch
- Endpoint: `POST /api/v1/orders/{orderNumber}/cancel` (requires `ROLE_CUSTOMER` + `PERM_CANCEL_OWN_ORDERS` and order ownership).
- Allowed strictly when `orderStatus` is in `PLACED`, `PENDING`, `CONFIRMED`, `PROCESSING`, `PACKED`, or `READY_FOR_DISPATCH`.
- Orders that are `DISPATCHED`, `DELIVERED`, `CANCELLED`, `REJECTED`, or `EXPIRED` cannot be cancelled (`400 Bad Request`).
- Cancellation marks open fulfillments/items `CANCELLED`, releases all `RESERVED` `inventory_reservation_items` via `InventoryReservationService.releaseReservation(...)` (`RESERVATION_RELEASE`), cancels `PENDING` COD `payments`, records audit logs + `order_status_history`, and dispatches cancellation emails (`order-cancelled.html`) and in-app alerts to customer, admins, and suppliers.

## Validated Reorder Workflow
- Endpoint: `POST /api/v1/orders/{orderNumber}/reorder` (requires `ROLE_CUSTOMER` + `PERM_PLACE_ORDERS`).
- Revalidates every historical line item against live product approval/active status, MOQ, increment steps, sellable stock, and Phase 5 bulk pricing tiers before adding/adjusting items in the persistent cart and returning a structured `ReorderResultDto` summary (`addedCount`, `adjustedCount`, `skippedCount`, and `messages`).
