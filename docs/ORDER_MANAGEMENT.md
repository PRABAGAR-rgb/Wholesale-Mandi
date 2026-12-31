# Wholesale Order Management

## Multi-Supplier Order Grouping (`order_fulfillments`)
- A single wholesale customer checkout creates one parent `orders` record (`AWM-YYYYMMDD-000001`) plus one `order_fulfillments` group per distinct supplier (`AWM-YYYYMMDD-000001-S01`, `-S02`, ...).
- Suppliers query `/api/v1/supplier/orders` scoped strictly to their own `supplier_id` via authenticated user lookup (`requireOwnSupplierId()`), preventing any cross-supplier visibility or mutation.
- Customers view unified order totals, delivery snapshots, supplier line-item groupings, and public status timeline entries via `/orders` and `/orders/:orderNumber`.

## Administrative Console & Analytics
- Admins and Super Admins manage all platform orders (`/admin/orders`), advance lifecycle transitions, mark Cash on Delivery payments (`COLLECTED` / `PAID` with collector audit metadata), manage serviceable PIN-code zones & delivery time slots (`/admin/delivery-zones`), and view KPIs or download CSV exports (`/admin/order-reports`) with CSV formula-injection neutralization.
