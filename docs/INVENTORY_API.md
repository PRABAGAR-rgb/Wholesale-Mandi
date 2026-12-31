# Phase 5 Product, Inventory & Pricing REST API Reference

## Public Catalogue & Price Preview
- `GET /api/v1/products` — Filter and paginate approved active products.
- `GET /api/v1/products/{idOrSlug}` & `GET /api/v1/products/slug/{slug}` — Retrieve active product details.
- `POST /api/v1/products/{id}/price-preview` — Compute authoritative backend wholesale tier price & stock check.
- `GET /api/v1/categories`, `GET /api/v1/categories/{slug}`, `GET /api/v1/categories/{idOrSlug}/products` — Active categories and category products.
- `GET /api/v1/uploads/products/{filename}` — Publicly serves validated uploaded product images.

## Admin Endpoints (`ROLE_ADMIN` / `ROLE_SUPER_ADMIN` + Granular Permissions)
- Categories: `GET/POST /api/v1/admin/categories`, `PUT/DELETE /api/v1/admin/categories/{id}`, `PATCH /api/v1/admin/categories/{id}/status`
- Products: `GET/POST /api/v1/admin/products`, `GET /api/v1/admin/products/suppliers`, `GET/PUT /api/v1/admin/products/{id}`, `PATCH /api/v1/admin/products/{id}/status`, `POST /api/v1/admin/products/{id}/approve`, `POST /api/v1/admin/products/{id}/reject`
- Product Media: `POST /api/v1/admin/products/{id}/images`, `PATCH /api/v1/admin/products/{id}/images/order`, `DELETE /api/v1/admin/products/{id}/images/{imageId}`
- Inventory: `GET /api/v1/admin/inventory`, `GET /api/v1/admin/inventory/{productId}`, `GET/POST /api/v1/admin/inventory/batches`, `POST /api/v1/admin/inventory/stock-in`, `POST /api/v1/admin/inventory/adjustments`, `GET /api/v1/admin/inventory/movements`, `GET /api/v1/admin/inventory/low-stock`, `GET /api/v1/admin/inventory/out-of-stock`, `GET /api/v1/admin/inventory/expiring`, `POST /api/v1/admin/inventory/expiry-sweep`, `GET /api/v1/admin/inventory/alerts`, `PATCH /api/v1/admin/inventory/alerts/{id}`, `GET/POST /api/v1/admin/inventory/wastage`
- Pricing: `GET /api/v1/admin/prices/today`, `POST /api/v1/admin/prices/bulk`, `GET/POST /api/v1/admin/products/{id}/prices`, `GET /api/v1/admin/products/{id}/price-history`, `GET/PUT /api/v1/admin/products/{id}/bulk-pricing`
- Reports & Audit: `GET /api/v1/admin/inventory/reports/dashboard`, `GET /api/v1/admin/inventory/reports/export?type=batches|wastage`, `GET /api/v1/admin/catalog-audit-logs`

## Supplier Endpoints (`ROLE_SUPPLIER_APPROVED` + Own-Resource Permissions)
- Products & Media: `GET/POST /api/v1/supplier/products`, `GET/PUT /api/v1/supplier/products/{id}`, `PATCH /api/v1/supplier/products/{id}/status`, `POST /api/v1/supplier/products/{id}/submit`, image upload/reorder/delete.
- Inventory, Wastage & Pricing: `GET /api/v1/supplier/inventory`, `GET /api/v1/supplier/inventory/batches`, `GET /api/v1/supplier/inventory/movements`, `POST /api/v1/supplier/inventory/stock-in`, `POST /api/v1/supplier/inventory/adjustments`, `GET/PATCH /api/v1/supplier/inventory/alerts`, `GET/POST /api/v1/supplier/inventory/wastage`, `POST /api/v1/supplier/products/{id}/prices`, `GET /api/v1/supplier/products/{id}/price-history`, `GET/PUT /api/v1/supplier/products/{id}/bulk-pricing`, `GET /api/v1/supplier/inventory/reports/dashboard`, `GET /api/v1/supplier/inventory/reports/export`.
