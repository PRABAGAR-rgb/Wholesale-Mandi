# FreshBulk Data Dictionary (Phase 2)

## 1. Enumerations (`com.freshbulk.enums`)

| Enum | Allowed String Values |
|---|---|
| `RoleName` | `SUPER_ADMIN`, `ADMIN`, `CUSTOMER`, `SUPPLIER`, `DELIVERY_PARTNER` |
| `AccountStatus` | `PENDING`, `ACTIVE`, `INACTIVE`, `SUSPENDED`, `BLOCKED` |
| `BusinessType` | `RETAILER`, `HOTEL`, `RESTAURANT`, `SUPERMARKET`, `VEGETABLE_VENDOR`, `CATERING`, `INDIVIDUAL`, `OTHER` |
| `VerificationStatus` | `PENDING`, `APPROVED`, `REJECTED`, `SUSPENDED` |
| `AddressType` | `HOME`, `BUSINESS`, `WAREHOUSE`, `OTHER` |
| `ProductStatus` | `DRAFT`, `PENDING_APPROVAL`, `ACTIVE`, `OUT_OF_STOCK`, `INACTIVE`, `ARCHIVED` |
| `ProductUnit` | `KG`, `GRAM`, `PIECE`, `BAG`, `CRATE`, `BUNCH`, `BOX` |
| `QualityGrade` | `GRADE_A`, `GRADE_B`, `GRADE_C` |
| `BatchStatus` | `AVAILABLE`, `DEPLETED`, `EXPIRED`, `DAMAGED`, `INACTIVE` |
| `InventoryMovementType` | `STOCK_IN`, `STOCK_OUT`, `RESERVED`, `RELEASED`, `DAMAGED`, `EXPIRED`, `RETURNED`, `ADJUSTMENT` |
| `CartStatus` | `ACTIVE`, `CONVERTED`, `ABANDONED` |
| `OrderStatus` | `PENDING`, `CONFIRMED`, `PROCESSING`, `PACKED`, `OUT_FOR_DELIVERY`, `DELIVERED`, `CANCELLED`, `REJECTED` |
| `PaymentStatus` | `PENDING`, `PARTIALLY_PAID`, `PAID`, `FAILED`, `REFUNDED` |
| `PaymentMethod` | `CASH_ON_DELIVERY`, `UPI`, `CARD`, `NET_BANKING`, `BANK_TRANSFER` |
| `DeliveryStatus` | `PENDING`, `ASSIGNED`, `PICKED_UP`, `IN_TRANSIT`, `DELIVERED`, `FAILED`, `RETURNED` |
| `AvailabilityStatus` | `AVAILABLE`, `ON_DELIVERY`, `OFFLINE`, `ON_LEAVE` |
| `ReviewStatus` | `PENDING`, `PUBLISHED`, `HIDDEN`, `REJECTED` |
| `NotificationType` | `ORDER_UPDATE`, `PAYMENT_UPDATE`, `DELIVERY_UPDATE`, `PRICE_UPDATE`, `LOW_STOCK`, `ACCOUNT_UPDATE`, `SYSTEM` |

---

## 2. Table & Column Definitions

### `users`
- `id` (`BIGINT` PK AUTO_INCREMENT), `full_name` (`VARCHAR(150)` NOT NULL), `email` (`VARCHAR(255)` NOT NULL UNIQUE `uk_users_email`), `phone_number` (`VARCHAR(20)` NOT NULL), `password_hash` (`VARCHAR(255)` NOT NULL), `profile_image_url` (`VARCHAR(500)` NULL), `account_status` (`VARCHAR(30)` NOT NULL DEFAULT `'PENDING'`), `email_verified` (`BOOLEAN` NOT NULL DEFAULT FALSE), `phone_verified` (`BOOLEAN` NOT NULL DEFAULT FALSE), `last_login_at` (`TIMESTAMP(6)` NULL), `created_at` (`TIMESTAMP(6)` NOT NULL), `updated_at` (`TIMESTAMP(6)` NOT NULL), `version` (`BIGINT` NOT NULL DEFAULT 0).

### `roles` & `user_roles`
- `roles`: `id` (`BIGINT` PK), `name` (`VARCHAR(40)` NOT NULL UNIQUE `uk_roles_name`), `description` (`VARCHAR(255)` NULL), `created_at` (`TIMESTAMP(6)` NOT NULL).
- `user_roles`: `user_id` (`BIGINT` FK -> `users.id`), `role_id` (`BIGINT` FK -> `roles.id`), `assigned_at` (`TIMESTAMP(6)` NOT NULL); composite PK `(user_id, role_id)`.

### `customer_profiles`, `supplier_profiles`, `delivery_partner_profiles`, `addresses`
- `customer_profiles`: `id` (`BIGINT` PK), `user_id` (`BIGINT` NOT NULL UNIQUE FK -> `users.id`), `business_name` (`VARCHAR(200)`), `business_type` (`VARCHAR(40)`), `gst_number` (`VARCHAR(20)` NULL), `contact_person` (`VARCHAR(150)`), `business_phone` (`VARCHAR(20)`), `credit_limit` (`DECIMAL(15,2)` DEFAULT `0.00`, `>= 0`), `verification_status` (`VARCHAR(30)`), `created_at`, `updated_at`.
- `supplier_profiles`: `id` (`BIGINT` PK), `user_id` (`BIGINT` NOT NULL UNIQUE FK -> `users.id`), `supplier_name` (`VARCHAR(200)`), `farm_name` (`VARCHAR(200)` NULL), `business_registration_number` (`VARCHAR(100)` NULL), `gst_number` (`VARCHAR(20)` NULL), `description` (`TEXT` NULL), `verification_status` (`VARCHAR(30)`), `rating` (`DECIMAL(3,2)` DEFAULT `0.00`, `0..5`), `created_at`, `updated_at`.
- `delivery_partner_profiles`: `id` (`BIGINT` PK), `user_id` (`BIGINT` NOT NULL UNIQUE FK -> `users.id`), `vehicle_type` (`VARCHAR(60)`), `vehicle_number` (`VARCHAR(30)`), `availability_status` (`VARCHAR(30)`), `verification_status` (`VARCHAR(30)`), `created_at`, `updated_at`.
- `addresses`: `id` (`BIGINT` PK), `user_id` (`BIGINT` FK -> `users.id`), `address_type` (`VARCHAR(30)`), `recipient_name` (`VARCHAR(150)`), `phone_number` (`VARCHAR(20)`), `address_line_1` (`VARCHAR(255)`), `address_line_2` (`VARCHAR(255)` NULL), `landmark` (`VARCHAR(150)` NULL), `city` (`VARCHAR(100)`), `district` (`VARCHAR(100)` NULL), `state` (`VARCHAR(100)`), `postal_code` (`VARCHAR(20)`), `country` (`VARCHAR(80)` DEFAULT `'India'`), `latitude` (`DECIMAL(10,7)` NULL), `longitude` (`DECIMAL(10,7)` NULL), `is_default` (`BOOLEAN`), `created_at`, `updated_at`.

### `categories`, `products`, `product_images`
- `categories`: `id` (`BIGINT` PK), `parent_id` (`BIGINT` NULL FK -> `categories.id`), `name` (`VARCHAR(120)`), `slug` (`VARCHAR(140)` UNIQUE), `description` (`TEXT` NULL), `image_url` (`VARCHAR(500)` NULL), `display_order` (`INT`), `is_active` (`BOOLEAN`), `created_at`, `updated_at`.
- `products`: `id` (`BIGINT` PK), `supplier_id` (`BIGINT` FK -> `supplier_profiles.id`), `category_id` (`BIGINT` FK -> `categories.id`), `name` (`VARCHAR(180)`), `slug` (`VARCHAR(200)` UNIQUE), `sku` (`VARCHAR(80)` UNIQUE), `description` (`TEXT` NULL), `short_description` (`VARCHAR(500)` NULL), `base_unit` (`VARCHAR(20)`), `base_price` (`DECIMAL(15,2)` `>= 0`), `minimum_order_quantity` (`DECIMAL(15,3)` `> 0`), `quantity_increment` (`DECIMAL(15,3)` `> 0`), `quality_grade` (`VARCHAR(20)`), `origin_location` (`VARCHAR(150)` NULL), `is_organic` (`BOOLEAN`), `is_featured` (`BOOLEAN`), `product_status` (`VARCHAR(30)`), `created_at`, `updated_at`, `version` (`BIGINT`).
- `product_images`: `id` (`BIGINT` PK), `product_id` (`BIGINT` FK -> `products.id` ON DELETE CASCADE), `image_url` (`VARCHAR(500)`), `alt_text` (`VARCHAR(255)` NULL), `display_order` (`INT`), `is_primary` (`BOOLEAN`), `created_at`.

### `inventory_batches` & `inventory_movements`
- `inventory_batches`: `id` (`BIGINT` PK), `product_id` (`BIGINT` FK -> `products.id`), `batch_number` (`VARCHAR(80)`), `received_quantity` (`DECIMAL(15,3)` `>= 0`), `available_quantity` (`DECIMAL(15,3)` `>= 0`), `reserved_quantity` (`DECIMAL(15,3)` `0 <= reserved <= available`), `damaged_quantity` (`DECIMAL(15,3)` `>= 0`), `purchase_price` (`DECIMAL(15,2)` `>= 0`), `harvest_date` (`DATE` NULL), `received_date` (`DATE`), `expiry_date` (`DATE` NULL), `storage_location` (`VARCHAR(150)` NULL), `batch_status` (`VARCHAR(30)`), `created_at`, `updated_at`, `version` (`BIGINT`); UNIQUE `(product_id, batch_number)`.
- `inventory_movements`: `id` (`BIGINT` PK), `inventory_batch_id` (`BIGINT` FK -> `inventory_batches.id`), `movement_type` (`VARCHAR(30)`), `quantity` (`DECIMAL(15,3)` `> 0`), `reference_type` (`VARCHAR(60)` NULL), `reference_id` (`BIGINT` NULL), `remarks` (`VARCHAR(500)` NULL), `performed_by` (`BIGINT` NULL FK -> `users.id`), `created_at`.

### `price_history` & `bulk_pricing`
- `price_history`: `id` (`BIGINT` PK), `product_id` (`BIGINT` FK -> `products.id`), `old_price` (`DECIMAL(15,2)` `>= 0`), `new_price` (`DECIMAL(15,2)` `>= 0`), `effective_at` (`TIMESTAMP(6)`), `changed_by` (`BIGINT` NULL FK -> `users.id`), `reason` (`VARCHAR(255)` NULL), `created_at`.
- `bulk_pricing`: `id` (`BIGINT` PK), `product_id` (`BIGINT` FK -> `products.id`), `minimum_quantity` (`DECIMAL(15,3)` `> 0`), `maximum_quantity` (`DECIMAL(15,3)` NULL `>= minimum_quantity`), `price_per_unit` (`DECIMAL(15,2)` `> 0`), `effective_from` (`TIMESTAMP(6)`), `effective_until` (`TIMESTAMP(6)` NULL `> effective_from`), `is_active` (`BOOLEAN`), `created_at`, `updated_at`.

### `carts` & `cart_items`
- `carts`: `id` (`BIGINT` PK), `user_id` (`BIGINT` FK -> `users.id`), `cart_status` (`VARCHAR(30)`), `active_user_id` (`BIGINT` GENERATED ALWAYS AS ... STORED UNIQUE), `created_at`, `updated_at`, `version` (`BIGINT`).
- `cart_items`: `id` (`BIGINT` PK), `cart_id` (`BIGINT` FK -> `carts.id`), `product_id` (`BIGINT` FK -> `products.id`), `quantity` (`DECIMAL(15,3)` `> 0`), `unit` (`VARCHAR(20)`), `estimated_unit_price` (`DECIMAL(15,2)` `>= 0`), `created_at`, `updated_at`; UNIQUE `(cart_id, product_id)`.

### `orders`, `order_items`, `order_status_history`
- `orders`: `id` (`BIGINT` PK), `order_number` (`VARCHAR(40)` UNIQUE), `customer_id` (`BIGINT` FK -> `users.id`), `order_status` (`VARCHAR(30)`), `payment_status` (`VARCHAR(30)`), `subtotal`, `discount_amount`, `tax_amount`, `delivery_charge`, `total_amount` (`DECIMAL(15,2)` `>= 0`), `currency` (`VARCHAR(3)` DEFAULT `'INR'`), `delivery_address_snapshot` (`TEXT`), `billing_address_snapshot` (`TEXT`), `customer_notes` (`VARCHAR(500)` NULL), `scheduled_delivery_date` (`DATE` NULL), `placed_at` (`TIMESTAMP(6)`), `created_at`, `updated_at`, `version` (`BIGINT`).
- `order_items`: `id` (`BIGINT` PK), `order_id` (`BIGINT` FK -> `orders.id`), `product_id` (`BIGINT` FK -> `products.id`), `supplier_id` (`BIGINT` FK -> `supplier_profiles.id`), `product_name_snapshot` (`VARCHAR(180)`), `sku_snapshot` (`VARCHAR(80)`), `quantity` (`DECIMAL(15,3)` `> 0`), `unit` (`VARCHAR(20)`), `unit_price`, `discount_amount`, `tax_amount`, `total_price` (`DECIMAL(15,2)` `>= 0`), `created_at`.
- `order_status_history`: `id` (`BIGINT` PK), `order_id` (`BIGINT` FK -> `orders.id`), `previous_status` (`VARCHAR(30)` NULL), `new_status` (`VARCHAR(30)`), `changed_by` (`BIGINT` NULL FK -> `users.id`), `remarks` (`VARCHAR(500)` NULL), `created_at`.

### `payments`, `deliveries`, `invoices`
- `payments`: `id` (`BIGINT` PK), `order_id` (`BIGINT` FK -> `orders.id`), `transaction_reference` (`VARCHAR(120)` NULL UNIQUE), `provider_order_id` (`VARCHAR(120)` NULL), `provider_payment_id` (`VARCHAR(120)` NULL UNIQUE), `payment_method` (`VARCHAR(30)`), `payment_status` (`VARCHAR(30)`), `amount` (`DECIMAL(15,2)` `> 0`), `currency` (`VARCHAR(3)`), `paid_at` (`TIMESTAMP(6)` NULL), `failure_reason` (`VARCHAR(500)` NULL), `created_at`, `updated_at`.
- `deliveries`: `id` (`BIGINT` PK), `order_id` (`BIGINT` FK -> `orders.id`), `delivery_partner_id` (`BIGINT` NULL FK -> `delivery_partner_profiles.id`), `tracking_number` (`VARCHAR(80)` UNIQUE), `delivery_status` (`VARCHAR(30)`), `scheduled_at`, `assigned_at`, `picked_up_at`, `delivered_at` (`TIMESTAMP(6)` NULL), `delivery_notes` (`VARCHAR(500)` NULL), `proof_of_delivery_url` (`VARCHAR(500)` NULL), `created_at`, `updated_at`.
- `invoices`: `id` (`BIGINT` PK), `order_id` (`BIGINT` UNIQUE FK -> `orders.id`), `invoice_number` (`VARCHAR(50)` UNIQUE), `invoice_date` (`DATE`), `subtotal`, `discount_amount`, `tax_amount`, `total_amount` (`DECIMAL(15,2)` `>= 0`), `billing_details_snapshot` (`TEXT`), `invoice_file_url` (`VARCHAR(500)` NULL), `created_at`.

### `reviews`, `wishlists`, `notifications`
- `reviews`: `id` (`BIGINT` PK), `user_id` (`BIGINT` FK -> `users.id`), `product_id` (`BIGINT` FK -> `products.id`), `order_item_id` (`BIGINT` UNIQUE FK -> `order_items.id`), `rating` (`INT` `1..5`), `comment` (`TEXT` NULL), `review_status` (`VARCHAR(30)`), `created_at`, `updated_at`.
- `wishlists`: `id` (`BIGINT` PK), `user_id` (`BIGINT` FK -> `users.id` ON DELETE CASCADE), `product_id` (`BIGINT` FK -> `products.id` ON DELETE CASCADE), `created_at`; UNIQUE `(user_id, product_id)`.
- `notifications`: `id` (`BIGINT` PK), `user_id` (`BIGINT` FK -> `users.id` ON DELETE CASCADE), `title` (`VARCHAR(200)`), `message` (`TEXT`), `notification_type` (`VARCHAR(30)`), `reference_type` (`VARCHAR(60)` NULL), `reference_id` (`BIGINT` NULL), `is_read` (`BOOLEAN`), `read_at` (`TIMESTAMP(6)` NULL), `created_at`.
