# FreshBulk Authentication & RBAC Test Report

## Summary

Verified on **2026-12-23** against the live **Arun Wholesale Mandi / FreshBulk** codebase (`backend` Spring Boot 4.0.0 / Java 21 / MySQL 8.0 + `frontend` React 19 / Vite 7).

| Suite | Command | Result | Scope & Notes |
|---|---|---|---|
| Backend Maven Verify | `.\mvnw.cmd clean verify` | **PASS** (`23` unit/integration tests run, `0` failures, `0` errors) | Includes `DevDataSeederTest`, `HealthControllerTest`, `Phase2RepositoryTest`, `Phase3AuthAndSecurityTest`, `Phase4CatalogueAndWishlistTest`, `MultiTabAuthAndRbacTest`. Note: `FreshBulkMySqlMigrationIT` (`failsafe`) skipped `1` test because `-Dmysql.it=true` was not passed; MySQL 8.0 Flyway validation (`14` migrations) was verified directly during live backend startup. |
| Frontend ESLint | `npm run lint` | **PASS** (`0` errors) | Full `frontend/src` lint check after final auth refactor. |
| Frontend Vitest | `npm test` | **PASS** (`3` test files, `19/19` tests passed) | `AuthAndRouting.test.jsx` (`7`), `Phase4CustomerFrontend.test.jsx` (`8`), `MultiTabAuthAndRbac.test.jsx` (`4`). |
| Frontend Production Build | `npm run build` | **PASS** (`vite build` exit `0`) | Compiled `2225` modules cleanly into `frontend/dist`. |
| Live API & Health Check | `.\scripts\check-health.ps1` | **PASS** (`5/5` endpoints HTTP 200) | Verified `/health`, `/categories`, `/products`, `/products/featured`, `/prices/today` on `localhost:8080`. |
| Playwright Multi-Tab E2E (`Scenarios A–K`) | Headless Microsoft Edge `159.0.4402.78` in **one shared `BrowserContext`** | **PASS** (`11/11` scenarios) | Executed against live `:5173` frontend + `:8080` backend + MySQL 8.0 `freshbulk_db` using temporary `e2e.*@freshbulk.test` accounts (cleaned up after test completion). |

## Verified Backend Security & RBAC Tests

Covered in [MultiTabAuthAndRbacTest.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/test/java/com/freshbulk/MultiTabAuthAndRbacTest.java) and [Phase3AuthAndSecurityTest.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/test/java/com/freshbulk/Phase3AuthAndSecurityTest.java):

- Independent concurrent login sessions (`SUPER_ADMIN`, `ADMIN`, `CUSTOMER`) generating distinct `sid` claims and `fb_rt_<sid>` cookies.
- Session substitution rejection (`X-Auth-Session-Id` mismatch and `X-Tab-Instance-Id` mismatch -> `401`, `SESSION_SUBSTITUTION_BLOCKED`).
- Refresh token rotation & replay detection (`REFRESH_TOKEN_REUSE_DETECTED`, revoking compromised session only).
- Independent single-tab logout (`POST /api/v1/auth/logout`) vs account-wide revocation (`POST /api/v1/auth/logout-all`).
- Granular RBAC boundaries (`CUSTOMER` blocked `403` on `/api/v1/super-admin/**` & `/api/v1/admin/**`; `ADMIN` blocked `403` on `/api/v1/super-admin/**`; unauthenticated `401` on protected APIs; `UNAUTHORIZED_ACCESS_ATTEMPT` logged).
- Last-Super-Admin protection, email verification gate, BCrypt >72-byte passphrase login, and login throttling.

## Verified Playwright Single-Context Multi-Tab Scenarios (`A–K`)

Executed inside a single `browser.newContext()` sharing origin cookies, `localStorage`, and `BroadcastChannel`:

- **Scenario A:** 5 tabs simultaneously authenticated (`SUPER_ADMIN`, `ADMIN`, `CUSTOMER`, `SUPPLIER`, `DELIVERY_PARTNER`) + 1 Guest tab (`Tab 6`); zero forbidden `localStorage` auth keys; 5 distinct `fb_rt_<sid>` cookies.
- **Scenario B:** Reloading Tabs 1–5 preserved each tab's independent account, dashboard URL, and `/auth/me` identity; Tab 6 stayed Guest. (Caught and resolved a React `<StrictMode>` double-refresh collision by adding single-flight coalescing across `initializeTabSession()`, `refreshTabSession()`, and `restoreSession()`.)
- **Scenario C:** Fresh Tab 7 started as Guest and redirected `/customer/dashboard` to `/login`.
- **Scenario D:** Duplicated Tab 8 carrying Tab 3's `sessionStorage` detected active Tab 3 via `BroadcastChannel`, regenerated a new `tabId`, cleared `freshbulk_tab_session_id`, and rendered as Guest while Tab 3 remained Customer.
- **Scenario E:** Logging out Tab 4 (`SUPPLIER`) via `Logout This Tab Only` logged out only Tab 4 while Tabs 1, 2, 3, and 5 remained active across reloads.
- **Scenario F:** Single-tab refresh on Tab 3 rotated `fb_rt_<sid3>` while leaving `fb_rt_<sid1>` unchanged and Tab 1 valid.
- **Scenario G:** Customer navigating to `/super-admin/dashboard` rendered `Access Denied` (`HTTP 403`) without losing its own session; `ADMIN` calling `/api/v1/super-admin/admins` returned `403`; Guest calling `/api/v1/wishlist` returned `401`.
- **Scenario H:** Customer JWT paired with Super Admin `X-Auth-Session-Id` returned `401` and recorded `SESSION_SUBSTITUTION_BLOCKED`.
- **Scenario I:** Replaying pre-rotation `fb_rt_<sid5>` returned `401`, revoked Tab 5 (`REFRESH_TOKEN_REUSE_DETECTED`), and preserved Tab 1.
- **Scenario J:** Customer 1 wishlist items and business addresses remained isolated from Customer 2 inside the same browser context.
- **Scenario K:** `Logout All Sessions` on Customer 2 (`Tab 9`) revoked both `Tab 9` and `Tab 10` (second Customer 2 tab) while leaving `Tab 1` (`SUPER_ADMIN`) and `Tab 2` (`ADMIN`) authenticated across reloads.
