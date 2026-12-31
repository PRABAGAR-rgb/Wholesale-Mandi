# Phase 6 REST API Reference

Base URL: `/api/v1` (all responses wrapped in `ApiResponse<T>`)

## Public Delivery Serviceability
- `GET /api/v1/delivery-zones/serviceability?postalCode={pin}&subtotal={amt}&deliveryDate={YYYY-MM-DD}` — Checks 6-digit Indian PIN code against active delivery zones, calculates fee/threshold, earliest IST date, and slot capacity.
- `GET /api/v1/delivery-zones/slots?deliveryDate={YYYY-MM-DD}` — Lists active wholesale time slots and remaining capacity.
- `GET /api/v1/delivery-zones` — Lists active delivery zones.

## Customer Persistent Cart (`ROLE_CUSTOMER` + `PERM_MANAGE_OWN_CART`)
- `GET /api/v1/cart` — Fetch DB cart with live bulk prices, discounts, tax, and stock checks.
- `POST /api/v1/cart/items` — Add or increment product in cart (`{ productId, quantity, sellingUnit }`).
- `PUT /api/v1/cart/items/{productId}` — Update item quantity (`{ quantity }`).
- `DELETE /api/v1/cart/items/{productId}` — Remove single product from cart.
- `DELETE /api/v1/cart` — Clear persistent cart.
- `POST /api/v1/cart/items/{productId}/move-to-wishlist` — Move cart item into wishlist.
- `POST /api/v1/cart/from-wishlist/{productId}?quantity={qty}` — Move wishlist item into persistent cart.
- `POST /api/v1/cart/sync-preview` — Merge non-authoritative guest preview items into customer cart on login.

## Customer Checkout & Orders (`ROLE_CUSTOMER`)
- `POST /api/v1/checkout/quote` (`PERM_PLACE_ORDERS`) — Generate server-verified quotation token (`QT-...`).
- `GET /api/v1/checkout/quote/{quoteToken}` (`PERM_PLACE_ORDERS`) — Revalidate active quote token.
- `POST /api/v1/orders` (`PERM_PLACE_ORDERS`) — Place idempotent COD order (`quoteToken`, `idempotencyKey`, delivery details).
- `GET /api/v1/orders` (`PERM_VIEW_OWN_ORDERS`) — Search/filter paginated own orders.
- `GET /api/v1/orders/{orderNumber}` (`PERM_VIEW_OWN_ORDERS`) — Get full order details, fulfillments, and timeline.
- `POST /api/v1/orders/{orderNumber}/cancel` (`PERM_CANCEL_OWN_ORDERS`) — Cancel order prior to dispatch (`{ reason, remarks }`).
- `POST /api/v1/orders/{orderNumber}/reorder` (`PERM_PLACE_ORDERS`) — Revalidate & add past items into active cart.

## Supplier Orders (`ROLE_SUPPLIER_APPROVED` + `PERM_MANAGE_OWN_SUPPLIER_ORDERS`)
- `GET /api/v1/supplier/orders` — List paginated own supplier fulfillments.
- `GET /api/v1/supplier/orders/{fulfillmentId}` — View own supplier fulfillment details.
- `PATCH /api/v1/supplier/orders/{fulfillmentId}/status` — Update fulfillment stage (`CONFIRMED`, `PACKED`, `READY_FOR_DISPATCH`, `DISPATCHED`, `REJECTED`).

## Admin Order & Delivery Zone Operations (`ADMIN` / `SUPER_ADMIN`)
- `GET /api/v1/admin/orders` (`PERM_MANAGE_ORDERS`) — Search platform orders.
- `GET /api/v1/admin/orders/{id}` (`PERM_MANAGE_ORDERS`) — View full order details & internal history.
- `PATCH /api/v1/admin/orders/{id}/status` (`PERM_MANAGE_ORDERS`) — Transition platform order status.
- `PATCH /api/v1/admin/orders/{id}/payment-status` (`PERM_MANAGE_ORDERS`) — Update COD collection (`COLLECTED` / `PAID`).
- `GET /api/v1/admin/order-reports` (`PERM_VIEW_ORDER_REPORTS`) — Order KPIs, top products, and supplier revenue summary.
- `GET /api/v1/admin/order-reports/export` (`PERM_VIEW_ORDER_REPORTS`) — Download CSV report.
- `GET / POST / PUT / PATCH /api/v1/admin/delivery-zones/**` (`PERM_MANAGE_DELIVERY_ZONES`) — Manage serviceable zones, PINs, fees, and slots.
