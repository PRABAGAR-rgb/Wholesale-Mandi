# FreshBulk Role & Permission Matrix

All permissions are defined in [PermissionName.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/enums/PermissionName.java) and seeded in [V14__create_auth_sessions_and_permissions.sql](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/resources/db/migration/V14__create_auth_sessions_and_permissions.sql).

## 1. Permission Matrix by Role

| Permission | Category | SUPER_ADMIN | ADMIN | CUSTOMER | SUPPLIER (Approved) | DELIVERY_PARTNER (Approved) |
|---|---|:---:|:---:|:---:|:---:|:---:|
| `MANAGE_ADMINS` | `PLATFORM_ADMINISTRATION` | Yes | No | No | No | No |
| `MANAGE_USERS` | `USER_MANAGEMENT` | Yes | Yes | No | No | No |
| `MANAGE_PLATFORM_SETTINGS` | `PLATFORM_ADMINISTRATION` | Yes | No | No | No | No |
| `VIEW_PLATFORM_REPORTS` | `REPORTING` | Yes | Yes | No | No | No |
| `APPROVE_SUPPLIERS` | `APPROVALS` | Yes | Yes | No | No | No |
| `APPROVE_PRODUCTS` | `CATALOGUE_MODERATION` | Yes | Yes | No | No | No |
| `MANAGE_CATEGORIES` | `CATALOGUE_MODERATION` | Yes | Yes | No | No | No |
| `MANAGE_OWN_PRODUCTS` | `SUPPLIER_OPERATIONS` | No | No | No | Yes | No |
| `MANAGE_OWN_INVENTORY` | `SUPPLIER_OPERATIONS` | No | No | No | Yes | No |
| `VIEW_CATALOGUE` | `STOREFRONT` | Yes | Yes | Yes | Yes | Yes |
| `MANAGE_OWN_WISHLIST` | `CUSTOMER_SHOPPING` | No | No | Yes | No | No |
| `MANAGE_OWN_CART` | `CUSTOMER_SHOPPING` | No | No | Yes | No | No |
| `VIEW_OWN_ORDERS` | `ORDERS` | No | No | Yes | Yes | No |
| `MANAGE_OWN_PROFILE` | `ACCOUNT` | Yes | Yes | Yes | Yes | Yes |
| `MANAGE_ASSIGNED_DELIVERIES` | `DELIVERY_OPERATIONS` | No | No | No | No | Yes |

> Pending or unapproved suppliers and delivery partners do not receive `MANAGE_OWN_PRODUCTS`, `MANAGE_OWN_INVENTORY`, `VIEW_OWN_ORDERS`, or `MANAGE_ASSIGNED_DELIVERIES` until approved.

## 2. Backend Endpoint Authorization Matrix

| Endpoint Group | Public | Auth Required | Required Role / Authority |
|---|---|---|---|
| `GET /api/v1/health`, `/actuator/health` | Yes | No | Public |
| `GET /api/v1/categories/**`, `/products/**`, `/search/**`, `/prices/**` | Yes | No | Public |
| `/api/v1/auth/csrf`, `/login`, `/register/**`, `/verify-email`, `/forgot-password`, `/reset-password` | Yes | No | Public (throttled where sensitive) |
| `/api/v1/auth/refresh`, `/auth/logout`, `/auth/logout-all` | Cookie + CSRF | Session Cookie + `X-Auth-Session-Id` + `X-Tab-Instance-Id` | Tab-scoped refresh/logout validation |
| `GET /api/v1/auth/me`, `/auth/sessions/**`, `/sessions/**`, `/users/me`, `/profile/**`, `/addresses/**`, `/notifications/**` | No | Yes | `isAuthenticated()` + record ownership check |
| `/api/v1/super-admin/**` | No | Yes | `hasRole('SUPER_ADMIN')` + method-level `PERM_MANAGE_ADMINS`, `PERM_VIEW_PLATFORM_REPORTS`, or `PERM_MANAGE_PLATFORM_SETTINGS` |
| `DELETE /api/v1/super-admin/sessions/{sessionId}` | No | Yes | `hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_PLATFORM_SETTINGS')` |
| `/api/v1/admin/users/**`, `/admin/delivery-partners/**`, `/admin/dashboard` | No | Yes | `hasAnyRole('ADMIN', 'SUPER_ADMIN')` + `PERM_MANAGE_USERS` / `PERM_VIEW_PLATFORM_REPORTS` |
| `/api/v1/admin/suppliers/**` | No | Yes | `hasAnyRole('ADMIN', 'SUPER_ADMIN')` + `PERM_APPROVE_SUPPLIERS` |
| `/api/v1/customer/**`, `/api/v1/wishlist/**` | No | Yes | `hasRole('CUSTOMER')` + `PERM_MANAGE_OWN_WISHLIST` (on wishlist endpoints) |
| `/api/v1/supplier/**` | No | Yes | `hasAuthority('ROLE_SUPPLIER_APPROVED')` |
| `/api/v1/delivery/**` | No | Yes | `hasAuthority('ROLE_DELIVERY_APPROVED')` |
