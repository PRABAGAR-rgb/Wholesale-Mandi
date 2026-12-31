# FreshBulk Phase 4 Customer Frontend Architecture

## Overview

The Phase 4 customer-facing frontend implements the B2B wholesale vegetable marketplace experience inside `frontend/src/` while preserving all Phase 1–3 authentication, role-based dashboards, profile management, and address management workflows.

## Routes Implemented

- `/` — `Home`: Hero banner, live categories grid, featured vegetables, active bulk tier offers, benefits, procurement steps, B2B customer groups, and seasonal produce.
- `/products` — `Products`: Complete wholesale catalogue with desktop sidebar filter panel, mobile filter drawer, URL query parameter synchronization, grid/list toggle, sorting, active filter chips, and pagination.
- `/products/:slug` — `ProductDetails`: Product image gallery with zoom modal, specifications and supplier summary, live bulk pricing tier table, decimal-safe `QuantitySelector`, estimated subtotal/savings calculator, Add to Cart Preview, Wishlist button, and related vegetables.
- `/categories` & `/categories/:slug` — `Categories` / `CategoryDetails`: Active categories with product counts, optional subcategories, breadcrumb navigation, and filtered category product grid.
- `/search?q=` — `SearchResults`: Search results for product names, SKUs, categories, and descriptions plus matching category cards and helpful empty states.
- `/market-prices` — `MarketPrices`: FreshBulk internal catalogue price table (`GET /api/v1/prices/today`) with search/category/sort filters, explicit demonstration-data notice, and Recharts historical line chart (`7` / `30` days).
- `/wishlist` — `Wishlist`: Customer database-backed wishlist (`GET`/`POST`/`DELETE /api/v1/wishlist`) with optimistic updates, API failure rollback, and guest login redirect preserving return destination.
- `/cart` — `Cart`: Frontend-only wholesale cart preview with automatic catalogue/stock revalidation via `getProductBySlug`, estimated bulk pricing breakdown, and explicit Phase 4 non-checkout notice.
- `/faq`, `/privacy-policy`, `/terms-and-conditions` — Wholesale information and placeholder policy templates.
- `/customer/profile` — Customer profile shortcut integrated with `/customer/dashboard`.

## State & Security Boundaries

- **No silent fake data fallback:** Catalogue, category, and market price views render explicit error states when the backend API is unreachable instead of substituting hardcoded sample lists.
- **No tokens or secrets in `localStorage`:** Access tokens remain in React memory; refresh tokens remain in `HttpOnly` cookies.
- **Separated cart preview storage:** Guest (`freshbulk_cart_preview_guest`) and authenticated (`freshbulk_cart_preview_user_<id>`) previews store only non-sensitive product preview items and revalidate live availability on restore.
