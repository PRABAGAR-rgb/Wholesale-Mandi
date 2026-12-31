# Phase 5 Test & Verification Report

## 1. Automated Backend Verification (`.\mvnw.cmd clean verify`)
- **Result:** `BUILD SUCCESS` (`297` main source files compiled, `11` test source files compiled)
- **Surefire Tests:** **`31/31` passed (`0` failures, `0` errors)** across all suites, including `Phase5ProductAndInventoryTest` (isolated H2 MySQL-mode DB + `GreenMail 2.1.2` mock SMTP).
- **Note on Failsafe IT:** `FreshBulkMySqlMigrationIT` was not executed (`-Dmysql.it=true` omitted); instead, Flyway `V16` was validated directly against live MySQL `8.0.46` `freshbulk_db`.

### Verified Scenarios in `Phase5ProductAndInventoryTest`
- Admin category creation, customer `403` RBAC rejection, and safe-delete refusal when products exist.
- Concurrency-safe unique SKU generation (`AWM-COU-...`), `DRAFT` visibility isolation, image upload validation (PNG accepted & served at `/api/v1/uploads/products/...`, `.exe` fake payload rejected with `400`).
- Cross-supplier ownership isolation (`403` when Supplier B requests Supplier A's product).
- Full product approval lifecycle (`DRAFT` -> `PENDING_APPROVAL` -> `REJECTED` with mandatory reason -> resubmission -> `ACTIVE`), plus Supplier sensitive-edit pending reapproval snapshot keeping customer catalogue data unchanged until Admin approval.
- Daily price update, bulk tier overlap rejection (`400`), and authoritative `POST /api/v1/products/{id}/price-preview` (`24.00/kg`, `1200.00` total, `300.00` savings) + MOQ violation rejection (`400`).
- Negative stock deduction rejection (`400`), adjustment audit trail, wastage cost calculation (`370.00`), `LOW_STOCK` alert creation, idempotent automated expiry sweep (`1` processed on first run, `0` on second), and CSV export (`TOM-B1`).
- FEFO stock reservation priority (`POT-EARLY` allocated before `POT-LATE`).

## 2. Automated Frontend Verification (`npm run lint; npm test; npm run build`)
- **ESLint (`eslint .`):** `0` errors, `0` warnings.
- **Vitest (`vitest run`):** **`5/5` test files, `29/29` tests passed** (including `Phase5ProductInventory.test.jsx` covering `ProductManagementView` approvals, `DailyPriceManagementView` live price diffs, `InventoryDashboardView` unit-grouped stock cards, `CategoryManagement` Admin route, and `ProductDetails` calling `previewWholesalePrice`).
- **Vite Production Build (`vite build`):** `2266` modules transformed (`dist/assets/index-B6OabONL.js`).

## 3. Live Full-Stack & MySQL `freshbulk_db` Verification
- **Flyway `V16` on MySQL `8.0.46`:** `Successfully validated 16 migrations`, `Current version of schema freshbulk_db: 16`, `Started FreshBulkApplication in 8.161 seconds`.
- **Health & Public Endpoints (`check-health.ps1`):** `[OK]` on `/health`, `/categories`, `/products`, `/products/featured`, `/prices/today`. Frontend dev server on `http://localhost:5173` returned HTTP `200`.
- **Live 3-Tab E2E API Flow (`Admin`, `Supplier`, `Customer`):** Verified independent tab logins (`X-Tab-Instance-Id`), category creation (`id=7`), supplier draft product (`AWM-EEB-0001`), stock adjustment (`80` -> `50`), wastage (`25`, cost impact `550.00`, `LOW_STOCK` triggered), Admin inventory dashboard (`totalProducts=21`, `lowStockCount=1`), Customer wholesale preview on `Carrot` (`id=4`, `50 KG` -> `₹34.00/kg`, total `₹1,700.00`, savings `₹300.00`), and `403` RBAC isolation; all temporary records cleanly deleted (`leftover_e2e_products=0`, `leftover_e2e_cats=0`).

## 4. Known Limitations & Environment Notes
- **Chrome DevTools Connection:** Live interactive browser clicking via the Chrome DevTools subagent could not connect in this session (`Could not find DevToolsActivePort` / `chrome://inspect/#remote-debugging` disabled); UI rendering and interactions are covered by Vitest (`29/29`), Vite production build, HTTP `200` on `:5173`, and live backend E2E verification.
- **Live Inbox Receipt:** Phase 5 email templates were verified end-to-end against `GreenMail 2.1.2` mock SMTP; live customer/supplier email dispatches were intentionally not triggered for `.local`/`.test` addresses.
