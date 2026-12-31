# FreshBulk Database Architecture (Phase 2)

- **Engine:** MySQL 8 (`InnoDB`)
- **Database Name:** `freshbulk_db` (dev/prod), `freshbulk_test_db` (dedicated integration test database)
- **Charset / Collation:** `utf8mb4` / `utf8mb4_unicode_ci`
- **Schema Management:** Flyway (`V1` through `V11` in `backend/src/main/resources/db/migration/`)
- **JPA Validation Mode:** `spring.jpa.hibernate.ddl-auto=validate` with UTC JDBC timezone (`hibernate.jdbc.time_zone=UTC`)

---

## 1. All 25 Normalized Tables

| # | Table | Migration | Purpose |
|---|---|---|---|
| 1 | `users` | `V1` | Core accounts, normalized unique email, account status, optimistic locking (`version`) |
| 2 | `roles` | `V1` | Platform RBAC role definitions (`SUPER_ADMIN`, `ADMIN`, `CUSTOMER`, `SUPPLIER`, `DELIVERY_PARTNER`) |
| 3 | `user_roles` | `V1` | Composite-PK many-to-many user-role assignments |
| 4 | `customer_profiles` | `V2` | B2B buyer business details, optional GST, credit limit (`>= 0`) |
| 5 | `supplier_profiles` | `V2` | Farm/mandi supplier verification & rating (`0.00`–`5.00`) |
| 6 | `delivery_partner_profiles` | `V2` | Vehicle and availability status for logistics partners |
| 7 | `addresses` | `V2` | Multiple shipping/billing/warehouse addresses per user (default country `India`) |
| 8 | `categories` | `V3` | Hierarchical produce categories (`parent_id` self-FK) |
| 9 | `products` | `V3` | Wholesale listings, unique SKU & slug, base unit, MOQ, increment, grade |
| 10 | `product_images` | `V3` | URL references for product imagery (no BLOB storage) |
| 11 | `inventory_batches` | `V4` | Per-batch perishable stock tracking, expiry dates, optimistic locking |
| 12 | `inventory_movements` | `V4` | Immutable audit ledger (`STOCK_IN`, `STOCK_OUT`, `RESERVED`, `RELEASED`, etc.) |
| 13 | `price_history` | `V5` | Historical base price audit trail |
| 14 | `bulk_pricing` | `V5` | Volume slab pricing with open upper bound (`maximum_quantity IS NULL`) |
| 15 | `carts` | `V6` | Customer carts; generated `active_user_id` enforces max 1 `ACTIVE` cart per user |
| 16 | `cart_items` | `V6` | Estimated line items (`UNIQUE (cart_id, product_id)`) |
| 17 | `orders` | `V7` | Wholesale orders with immutable address snapshots & optimistic locking |
| 18 | `order_items` | `V7` | Multi-supplier order lines with product name, SKU, and price snapshots |
| 19 | `order_status_history` | `V7` | Full status transition audit log |
| 20 | `payments` | `V8` | Payment attempts and unique provider references (no card/CVV/UPI PIN storage) |
| 21 | `deliveries` | `V8` | Shipment tracking & split-delivery readiness |
| 22 | `invoices` | `V8` | One-to-one billing invoice per order with billing snapshot |
| 23 | `reviews` | `V9` | Verified-purchase reviews (`UNIQUE (order_item_id)`, rating 1–5) |
| 24 | `wishlists` | `V9` | Saved products (`UNIQUE (user_id, product_id)`) |
| 25 | `notifications` | `V9` | In-app notification records and read tracking |

---

## 2. Core Domain Rules

### Monetary & Quantity Precision
- Monetary fields (`base_price`, `purchase_price`, `price_per_unit`, `subtotal`, `tax_amount`, `total_amount`, `amount`, `credit_limit`): **`DECIMAL(15, 2)`** mapped to `java.math.BigDecimal`. Never `FLOAT` or `DOUBLE`.
- Quantity fields (`minimum_order_quantity`, `quantity_increment`, `received_quantity`, `available_quantity`, `reserved_quantity`, `quantity`): **`DECIMAL(15, 3)`** mapped to `java.math.BigDecimal` relative to `products.base_unit` (`KG`, `GRAM`, `PIECE`, `BAG`, `CRATE`, `BUNCH`, `BOX`).
- Future order calculations will use consistent `RoundingMode.HALF_UP` at scale `2` for line totals and taxes.

### Inventory & FEFO Allocation Rules
- `products` never duplicates stock totals. All stock lives in `inventory_batches`.
- `available_quantity` = physically sellable units in the batch before reservation.
- `reserved_quantity` = units held for pending/in-flight orders (`0 <= reserved_quantity <= available_quantity`).
- **Immediately sellable stock** = `available_quantity - reserved_quantity`.
- **FEFO (First Expired, First Out):** `InventoryBatchRepository.findEligibleFefoBatches` orders `AVAILABLE` non-expired batches with `(available_quantity - reserved_quantity) > 0` by non-null `expiry_date ASC`, then `received_date ASC`.
- **Concurrency control:** `inventory_batches.version` (`@Version`) prevents lost updates. Future reservation services will combine `@Transactional` with pessimistic or optimistic retry loops + `inventory_movements` ledger entries.

### Wholesale Bulk Pricing Rules
- Tier prices must be `> 0`, `minimum_quantity > 0`, and `effective_until > effective_from` (when bounded).
- Open-ended top slab uses `maximum_quantity IS NULL` (e.g., `100.000+` kg).
- Future pricing administration services must run `BulkPricingRepository.findOverlappingTiers(...)` inside a `@Transactional` boundary (with a product-level lock) before inserting or updating tiers to guarantee zero overlapping slabs during the same effective window.

### Order Snapshot & Data Retention Policies
- `orders` preserves `delivery_address_snapshot` and `billing_address_snapshot`.
- `order_items` preserves `product_name_snapshot`, `sku_snapshot`, `unit_price`, `tax_amount`, and `total_price`.
- `invoices` preserves `billing_details_snapshot`.
- Foreign keys on financial, order, inventory movement, and user-owned transactional records use `ON DELETE RESTRICT`. Never cascade deletions from `users` or `products` into `orders`, `order_items`, `payments`, or `invoices`.
- Future `order_number` (`FB-YYYY-000001`) generation must use an atomic database sequence or dedicated sequence row lock—never `COUNT(*)`.

---

## 3. Indexes Summary (`V10`)

- `idx_users_account_status`: Accelerates admin account-status filtering.
- `idx_addresses_user_default`: Fast lookup of a user's addresses and default address.
- `idx_categories_active_order`: Active storefront category listing sorted by `display_order`.
- `idx_products_category_status`, `idx_products_supplier_status`, `idx_products_status_featured`, `idx_products_name`: Catalog filtering, supplier dashboards, featured items, and name search.
- `idx_inventory_batches_product_status_expiry`: FEFO batch lookup and expiry monitoring.
- `idx_inventory_movements_batch_created`: Chronological audit history per batch.
- `idx_price_history_product_effective`: Historical wholesale price timeline per product.
- `idx_bulk_pricing_product_active_qty`: Active pricing slab evaluation.
- `idx_orders_customer_placed`, `idx_orders_status_created`: Customer order history and operations queue.
- `idx_order_items_order`, `idx_order_items_supplier_created`: Order line retrieval and supplier fulfillment views.
- `idx_order_status_history_order_created`: Status audit trail per order.
- `idx_payments_order_status`: Payment reconciliation per order.
- `idx_deliveries_partner_status`, `idx_deliveries_order`: Delivery partner workload and order shipment lookup.
- `idx_reviews_product_status`: Published product review pagination.
- `idx_notifications_user_read_created`: Unread badge counts and notification inbox pagination.
