# Wholesale Shopping Cart Architecture

## Persistent DB Storage
- Authenticated `CUSTOMER` accounts store cart state in MySQL (`carts` and `cart_items`).
- `carts.active_user_id` enforces at most one `ACTIVE` cart per user via `uk_carts_active_user`. Upon order placement, the active cart transitions to `CONVERTED`, freeing the unique constraint for future orders.
- Unauthenticated storefront visitors retain a tab-scoped `localStorage` preview (`freshbulk_cart_preview_guest_<tabId>`), which is optionally synced via `POST /api/v1/cart/sync-preview` and cleared upon customer sign-in.

## Backend Revalidation Rules (`CartValidationService`)
1. Every read, add, update, and checkout quote re-queries live `products`, `bulk_pricing`, and `inventory_batches` sellable totals (`available_quantity - reserved_quantity` across non-expired `AVAILABLE` batches in `Asia/Kolkata`).
2. `cart_items.estimated_unit_price` is never trusted as authoritative; tier pricing, wholesale savings, and configured `products.tax_rate` are always computed freshly on the backend using `BigDecimal`.
3. Quantity rules enforce:
   - Active approved product + approved active supplier + active category
   - Selling unit matching `product.baseUnit` (`KG`, `GRAM`, `TONNE`, `BAG`, `CRATE`, `BOX`, `BUNCH`, `PIECE`)
   - `quantity >= product.minimumOrderQuantity`
   - `(quantity - MOQ) % quantityIncrement == 0`
   - `quantity <= currentSellableStock`

## Wishlist & Cart Interop
- `POST /api/v1/cart/items/{productId}/move-to-wishlist` moves a cart line into `wishlists` atomically.
- `POST /api/v1/cart/from-wishlist/{productId}` validates current MOQ/stock and adds the vegetable into `cart_items` before removing it from `wishlists`.
