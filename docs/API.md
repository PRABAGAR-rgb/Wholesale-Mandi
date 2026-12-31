# FreshBulk REST API Reference (Phase 3)

**Base URL (Dev):** `http://localhost:8080/api/v1`  
**Interactive Docs (Dev only):** `http://localhost:8080/swagger-ui/index.html`

All endpoints return the standard `ApiResponse<T>` envelope:

```json
{
  "success": true,
  "message": "Human-readable status",
  "data": {},
  "timestamp": "2026-12-23T12:00:00Z"
}
```

---

## 1. Health & System

- `GET /api/v1/health` (Public): Returns HTTP `200` when MySQL is connected (`SELECT 1`), HTTP `503` when unavailable.
- `GET /actuator/health` (Public): Spring Boot Actuator health status.

---

## 2. Authentication & Session Management (`/api/v1/auth`)

| Method | Endpoint | Auth | Notes |
|---|---|---|---|
| `GET` | `/api/v1/auth/csrf` | Public | Issues `XSRF-TOKEN` cookie and returns `{ "token": "..." }` |
| `POST` | `/api/v1/auth/register/customer` | Public | Registers Customer (`PENDING` until email verification) |
| `POST` | `/api/v1/auth/register/supplier` | Public | Registers Supplier (`PENDING` email verification + admin approval) |
| `POST` | `/api/v1/auth/register/delivery-partner` | Public | Registers Delivery Partner (`PENDING` email verification + admin approval) |
| `POST` | `/api/v1/auth/login` | Public | Issues JWT access token + `HttpOnly` `freshbulk_refresh_token` cookie |
| `POST` | `/api/v1/auth/refresh` | Cookie + CSRF | Rotates refresh token; detects reuse & revokes compromised family |
| `POST` | `/api/v1/auth/logout` | Cookie + CSRF | Revokes current refresh token family and clears cookie |
| `POST` | `/api/v1/auth/logout-all` | Bearer + CSRF | Revokes all active sessions for the authenticated user |
| `GET` | `/api/v1/auth/sessions` | Bearer | Lists active refresh sessions for the current user |
| `DELETE` | `/api/v1/auth/sessions/{id}` | Bearer | Revokes a specific session owned by the current user |
| `POST` | `/api/v1/auth/verify-email` | Public | Single-use 24h email verification token confirmation |
| `POST` | `/api/v1/auth/resend-verification` | Public | Rate-limited, anti-enumeration verification resend |
| `POST` | `/api/v1/auth/forgot-password` | Public | Rate-limited, anti-enumeration 15-minute reset request |
| `POST` | `/api/v1/auth/reset-password` | Public | Single-use token password reset / invited admin activation |
| `POST` | `/api/v1/auth/change-password` | Bearer | Authenticated password change (revokes active sessions) |

---

## 3. Users, Profiles, Addresses & Notifications

- `GET /api/v1/users/me` (Bearer): Current user summary
- `GET /api/v1/profile`, `PATCH /api/v1/profile` (Bearer): Personal profile read & restricted update (`fullName`, `phoneNumber`)
- `GET /api/v1/profile/business`, `PATCH /api/v1/profile/business` (Bearer): Role-specific business/vehicle profile read & update
- `GET /api/v1/addresses`, `POST /api/v1/addresses`, `PUT /api/v1/addresses/{id}`, `DELETE /api/v1/addresses/{id}`, `PATCH /api/v1/addresses/{id}/default` (Bearer): User-owned addresses with transactional default enforcement & Indian 6-digit PIN validation
- `GET /api/v1/notifications`, `GET /api/v1/notifications/unread-count`, `PATCH /api/v1/notifications/{id}/read`, `PATCH /api/v1/notifications/read-all` (Bearer): Internal database notifications

---

## 4. Role Dashboards, Admin & Super Admin

- `GET /api/v1/customer/dashboard` (`CUSTOMER`)
- `GET /api/v1/supplier/dashboard` (`SUPPLIER` + `APPROVED`)
- `GET /api/v1/delivery/dashboard` (`DELIVERY_PARTNER` + `APPROVED`)
- `GET /api/v1/admin/dashboard` (`ADMIN` or `SUPER_ADMIN`)
- `GET /api/v1/admin/users`, `GET /api/v1/admin/users/{id}`, `PATCH /api/v1/admin/users/{id}/status` (`ADMIN` or `SUPER_ADMIN`; non-Super-Admin cannot modify `ADMIN`/`SUPER_ADMIN`)
- `GET /api/v1/admin/suppliers/pending`, `PATCH /api/v1/admin/suppliers/{id}/approve`, `PATCH /api/v1/admin/suppliers/{id}/reject` (`ADMIN` or `SUPER_ADMIN`)
- `GET /api/v1/admin/delivery-partners/pending`, `PATCH /api/v1/admin/delivery-partners/{id}/approve`, `PATCH /api/v1/admin/delivery-partners/{id}/reject` (`ADMIN` or `SUPER_ADMIN`)
- `GET /api/v1/super-admin/dashboard` (`SUPER_ADMIN`)
- `GET /api/v1/super-admin/admins`, `POST /api/v1/super-admin/admins`, `PATCH /api/v1/super-admin/admins/{id}/status` (`SUPER_ADMIN`; protects last active Super Admin)
- `GET /api/v1/super-admin/audit-logs` (`SUPER_ADMIN`; paginated filter by `eventType`, `userId`, `fromDate`, `toDate`)

---

## 5. Public Catalogue & Customer Wishlist Endpoints (Phase 4)

See [docs/CATALOGUE_API.md](CATALOGUE_API.md) for full query parameters and schemas:

- Public GET: `/api/v1/categories`, `/api/v1/categories/{slug}`, `/api/v1/products`, `/api/v1/products/featured`, `/api/v1/products/{slug}`, `/api/v1/products/{slug}/related`, `/api/v1/products/{slug}/bulk-pricing`, `/api/v1/products/{slug}/price-history`, `/api/v1/search/suggestions`, `/api/v1/prices/today`
- Authenticated `CUSTOMER`: `GET /api/v1/wishlist`, `POST /api/v1/wishlist/items`, `DELETE /api/v1/wishlist/items/{productId}`, `GET /api/v1/wishlist/count`

---

## 6. Standard Error Status Codes

- `400 Bad Request`: Validation failures or mismatched passwords/PINs
- `401 Unauthorized`: Missing/invalid/expired/reused token or invalid login credentials
- `403 Forbidden`: Insufficient role, unapproved account, unverified email, or mandatory password change required
- `404 Not Found`: Missing or non-owned resource
- `409 Conflict`: Duplicate email or resource conflict
- `429 Too Many Requests`: Persistent auth rate limit exceeded
