# FreshBulk – Wholesale Vegetable Marketplace

**Tagline:** *Fresh Vegetables. Better Prices.*  
**Subtitle:** *Bulk buying made simple for your business.*

FreshBulk is a B2B wholesale vegetable e-commerce platform designed for vegetable wholesalers, retailers, restaurants, hotels, supermarkets, suppliers, and vegetable vendors.

> **Project Status: Phase 10 Complete (Production Hardened & Deployment Ready)**  
> **Arun Wholesale Mandi (`FreshBulk`)** delivers Phases 1–10: React 19 + Vite + Tailwind CSS v4 storefront (PWA, EN/TA/HI i18n, SEO, code-split chunks, accessible UI & legal policies), Spring Boot `4.0.0` + Java 21 backend (Stateless JWT + independent browser-tab sessions, optional TOTP MFA, RBAC, sliding-window API rate limits, request correlation & structured logs, centralized Gmail SMTP outbox, Razorpay online payments & webhooks, Indian GST PDF invoicing, FEFO batch inventory, ERP purchases/ledgers/P&L, rolling-origin statistical forecasting, read-only BI assistant, and CSV/Excel/PDF report center), MySQL 8 `freshbulk_db` (`V1`–`V22`), Docker Compose + Nginx + GitHub Actions CI/CD + Prometheus/Grafana monitoring + automated SHA-256 verified database backup & restore scripts.

---

## Project Objectives

- Provide a scalable, layered full-stack architecture separating `frontend/` and `backend/`.
- Enforce secure credential management via environment variables (zero hardcoded secrets).
- Verify real MySQL 8 connectivity through `GET /api/v1/health` and Spring Boot Actuator.
- Deliver a responsive, accessible, mobile-first wholesale UI with clear demonstration data labels.

---

## Technology Stack

### Frontend (`frontend/`)
- React 19 + Vite
- JavaScript (ES Modules)
- Tailwind CSS v4 (`@tailwindcss/vite`)
- React Router DOM
- Axios
- Lucide React
- Recharts
- Leaflet & React Leaflet (`v5`)

### Backend (`backend/`)
- Java 21 LTS
- Spring Boot `3.5.16`
- Razorpay Java SDK (`1.4.10`) & Apache PDFBox (`3.0.8`)
- Spring Web, Spring Data JPA, Spring Security, Jakarta Bean Validation
- Hibernate (`ddl-auto: validate`)
- Flyway (`flyway-core`, `flyway-mysql`)
- Lombok
- Spring Boot Actuator & DevTools
- Springdoc OpenAPI / Swagger UI (`2.8.17`)
- Maven Wrapper (`mvnw` / `mvnw.cmd`)

### Database
- MySQL 8 (`freshbulk_db`, `utf8mb4` / `utf8mb4_unicode_ci`)

---

## Architecture Overview

```text
React (Vite :5173)  ──Axios (CORS)──▶  Spring Boot (:8080, /api/v1)
                                            │
                          ┌─────────────────┴─────────────────┐
                    HealthController                    SecurityConfig
                          │                            (Stateless / JWT-ready)
                    HealthService
                          │
                  JdbcTemplate (SELECT 1) ──▶ MySQL 8 (freshbulk_db :3306)
```

For full architectural details, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Folder Structure

```text
.
├── frontend/                  # React + Vite + Tailwind CSS v4 SPA
├── backend/                   # Spring Boot 3.5 + Java 21 Maven service
├── database/
│   └── init.sql               # MySQL database initialization script
├── docs/
│   ├── ARCHITECTURE.md
│   ├── API.md
│   ├── SETUP.md
│   ├── RBAC_ARCHITECTURE.md
│   ├── ROLE_PERMISSION_MATRIX.md
│   ├── MULTI_TAB_AUTHENTICATION.md
│   ├── SESSION_SECURITY.md
│   ├── AUTHENTICATION_TEST_REPORT.md
│   ├── EMAIL_SERVICE.md
│   ├── GMAIL_SMTP_SETUP.md
│   ├── EMAIL_API.md
│   ├── EMAIL_SECURITY.md
│   ├── EMAIL_TEMPLATES.md
│   ├── EMAIL_TEST_REPORT.md
│   ├── PHASE_5_IMPLEMENTATION.md
│   ├── PHASE_6_IMPLEMENTATION.md
│   ├── PHASE_7_IMPLEMENTATION.md
│   ├── PURCHASE_MANAGEMENT.md
│   ├── GOODS_RECEIPT.md
│   ├── QUOTATION_MANAGEMENT.md
│   ├── CUSTOMER_CREDIT.md
│   ├── CUSTOMER_LEDGER.md
│   ├── SUPPLIER_LEDGER.md
│   ├── PAYMENT_RECORDING.md
│   ├── EXPENSE_MANAGEMENT.md
│   ├── INVENTORY_COSTING.md
│   ├── PROFIT_LOSS_CALCULATION.md
│   ├── STOCK_WASTAGE.md
│   ├── RETURN_MANAGEMENT.md
│   ├── BUSINESS_REPORTS.md
│   ├── PHASE_7_API.md
│   ├── PHASE_7_SECURITY.md
│   ├── PHASE_7_TEST_REPORT.md
│   └── PHASE_8_*.md               # 16 Phase 8 architecture, Razorpay, GST, invoice, delivery & COD guides
├── scripts/
│   ├── setup.ps1              # Environment check and initial verification
│   ├── start-backend.ps1      # Loads backend/.env & runs Spring Boot
│   └── start-frontend.ps1     # Runs Vite dev server on port 5173
├── .vscode/                   # Workspace settings, extensions, launch configs
├── .gitignore
└── README.md
```

---

## Prerequisites

- **Java 21 LTS** (e.g., Eclipse Temurin JDK 21) with `JAVA_HOME` configured
- **Node.js LTS & npm**
- **MySQL 8.0** running on `localhost:3306`
- **Git**
- Global Maven is **not** required; `backend/mvnw.cmd` is included.

---

## Database Setup

1. Execute `database/init.sql` as a privileged MySQL administrator to create `freshbulk_db`.
2. Create a dedicated development user (`freshbulk_user`) instead of using `root` in application configs:

```sql
CREATE DATABASE IF NOT EXISTS freshbulk_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'freshbulk_user'@'localhost' IDENTIFIED BY 'replace_with_your_password';
GRANT ALL PRIVILEGES ON freshbulk_db.* TO 'freshbulk_user'@'localhost';
FLUSH PRIVILEGES;
```

See [docs/SETUP.md](docs/SETUP.md) for MySQL CLI and MySQL Workbench instructions.

---

## Environment Variable Configuration

Spring Boot does **not** automatically read `.env` files. Copy the example files and load variables into PowerShell (or use `scripts/start-backend.ps1`, which loads `backend/.env` for you):

```powershell
Copy-Item backend\.env.example backend\.env
Copy-Item frontend\.env.example frontend\.env
```

Edit `backend/.env` with your local MySQL password (never commit `.env`):

```env
DB_HOST=localhost
DB_PORT=3306
DB_NAME=freshbulk_db
DB_USERNAME=freshbulk_user
DB_PASSWORD=replace_with_your_password
SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=dev
FRONTEND_URL=http://localhost:5173
```

To load variables manually in PowerShell 5.1:

```powershell
$env:DB_HOST="localhost"
$env:DB_PORT="3306"
$env:DB_NAME="freshbulk_db"
$env:DB_USERNAME="freshbulk_user"
$env:DB_PASSWORD="Prabha@123"
$env:SPRING_PROFILES_ACTIVE="dev"
$env:FRONTEND_URL="http://localhost:5173"
```

---

## Backend Setup & Run

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

Start with the helper script (loads `backend/.env`):

```powershell
.\scripts\start-backend.ps1
```

Or manually after exporting environment variables:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

---

## Frontend Setup & Run

```powershell
cd frontend
npm install
npm run lint
npm run build
npm run dev
```

Or run via script:

```powershell
.\scripts\start-frontend.ps1
```

---


## API Endpoints (Phase 1)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/health` | Verifies backend and live MySQL connectivity (`200` / `503`) |
| `GET` | `/actuator/health` | Spring Boot Actuator health endpoint |
| `GET` | `/swagger-ui/index.html` | Swagger UI (enabled in `dev` profile only) |
| `GET` | `/v3/api-docs` | OpenAPI 3 specification JSON (`dev` profile only) |

See [docs/API.md](docs/API.md), [docs/EMAIL_API.md](docs/EMAIL_API.md), [docs/GMAIL_SMTP_SETUP.md](docs/GMAIL_SMTP_SETUP.md), [docs/PHASE_6_IMPLEMENTATION.md](docs/PHASE_6_IMPLEMENTATION.md), and [docs/ORDER_API.md](docs/ORDER_API.md) for API contracts and phase guides.

---

## Development URLs

- **Frontend App:** `http://localhost:5173`
- **Backend Health API:** `http://localhost:8080/api/v1/health`
- **Actuator Health:** `http://localhost:8080/actuator/health`
- **Swagger UI (dev):** `http://localhost:8080/swagger-ui/index.html`
- **OpenAPI JSON (dev):** `http://localhost:8080/v3/api-docs`

---

## Troubleshooting

- **MySQL connection refused / Access denied:** Confirm the `MySQL80` Windows service is running, `freshbulk_db` exists, and `DB_USERNAME` / `DB_PASSWORD` are set in your active PowerShell session (or `backend/.env` when using `start-backend.ps1`).
- **Port 8080 or 5173 already in use:** Identify the process with `Get-NetTCPConnection -LocalPort 8080,5173` before changing `SERVER_PORT` or stopping the conflicting process.
- **CORS error in browser:** Verify `FRONTEND_URL` in the backend matches `http://localhost:5173`.
- **Frontend shows "Backend unavailable":** Ensure Spring Boot is running on port `8080` and `VITE_API_BASE_URL` points to `http://localhost:8080/api/v1`.

---

## Future Development Roadmap

- **Phase 2:** Database schema via Flyway migrations, user/supplier/admin entities, JWT authentication & role-based security.
- **Phase 3:** Wholesale product catalog CRUD, slab pricing, inventory & stock lots, category management.
- **Phase 4:** Complete customer-facing storefront, category/search catalogue, bulk pricing calculator, market trends, wishlist, and cart preview.
- **Phase 5:** Wholesale product & category administration, supplier product approvals, FEFO batch inventory, daily & bulk pricing, expiry/low-stock alerts, wastage, and inventory analytics.
- **Phase 6:** Persistent DB wholesale shopping cart, delivery serviceability zones & scheduled slots, server checkout quotes, idempotent COD order placement, FEFO stock reservation & dispatch deduction, multi-supplier fulfillments, cancellation/reorder, and order reports.
- **Future Phases:** Online payment gateway settlement, refunds, PDF invoices, delivery partner dispatch assignment, and live GPS tracking.
