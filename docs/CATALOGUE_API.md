# FreshBulk Catalogue & Wishlist API Reference (Phase 4)

**Base URL:** `http://localhost:8080/api/v1`

## 1. Public Read-Only Catalogue Endpoints

All public endpoints filter out `DRAFT`, `PENDING_APPROVAL`, `OUT_OF_STOCK`, `INACTIVE`, and `ARCHIVED` products, inactive categories, and products from unapproved suppliers (`VerificationStatus != APPROVED`). Private supplier details (`email`, `phoneNumber`, `gstNumber`, `purchasePrice`, `storageLocation`) are never exposed.

### Categories

- `GET /api/v1/categories` — Active category hierarchy with public active product counts.
- `GET /api/v1/categories/{slug}` — Single active category with direct subcategories and product count (`404` if missing/inactive).

### Products

- `GET /api/v1/products` — Paginated, sortable, filterable public wholesale vegetable catalogue.
  - Query params:
    - `page` (default `0`), `size` (default `20`, max `50`)
    - `q` (matches name, SKU, category name, short description, description)
    - `category` (category slug; includes active direct subcategories)
    - `minPrice`, `maxPrice` (`BigDecimal`)
    - `grade` (`GRADE_A`, `GRADE_B`, `GRADE_C`)
    - `availableOnly` (`true`/`false` via non-expired `InventoryBatch` sellable stock `availableQuantity - reservedQuantity > 0`)
    - `organicOnly` (`true`/`false`)
    - `supplierId` (`Long`)
    - `unit` (`KG`, `GRAM`, `PIECE`, `BAG`, `CRATE`, `BUNCH`, `BOX`)
    - `maxMinOrderQty` (`BigDecimal`)
    - `featuredOnly` (`true`/`false`)
    - `sort` (whitelisted: `relevance`, `price,asc`, `price,desc`, `name,asc`, `name,desc`, `newest`; unsupported expressions return `400`)
- `GET /api/v1/products/featured?limit=8` — Featured active wholesale products.
- `GET /api/v1/products/{slug}` — Full product detail DTO including ordered `images`, sellable `availableStock`, active `bulkPricingTiers`, and `priceSourceLabel` (`404` if unavailable/unapproved).
- `GET /api/v1/products/{slug}/related?limit=4` — Active related products in the same category.
- `GET /api/v1/products/{slug}/bulk-pricing` — Currently effective active `BulkPricingTierDto` slabs.

### Search & Catalogue Prices

- `GET /api/v1/search/suggestions?q=&limit=6` — Matching product suggestions and active categories.
- `GET /api/v1/prices/today?q=&category=&sort=name,asc` — FreshBulk internal catalogue prices and latest recorded price delta (`demonstrationData: true`; external mandi APIs are not implemented yet).
- `GET /api/v1/products/{slug}/price-history?days=30` — Recorded `PriceHistory` points ordered chronologically (returns empty array if no history exists).

## 2. Customer Wishlist Endpoints (`ROLE_CUSTOMER`)

Protected by JWT authentication + `@PreAuthorize("hasRole('CUSTOMER')")` + endpoint-level RBAC in `SecurityConfig`:

- `GET /api/v1/wishlist?page=0&size=20` — Paginated customer-owned wishlist items with live price and sellable stock.
- `POST /api/v1/wishlist/items` — Body `{ "productId": 101 }`. Returns `201 Created`; returns `409 Conflict` if duplicate, `404` if product is missing/inactive.
- `DELETE /api/v1/wishlist/items/{productId}` — Removes the item owned by the authenticated customer (`404` if not in caller's wishlist).
- `GET /api/v1/wishlist/count` — Returns `{ "count": <number> }`.
