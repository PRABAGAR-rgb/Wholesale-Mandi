# FreshBulk / Arun Wholesale Mandi – Project Health Report

**Verification Timestamp:** 2026-12-23  
**Project Root:** `D:\Whole Sale Vegetables\Arun Wholesale Mandi`

---

## 1. Component Health Matrix

| Component | Status | Verified Details |
|---|---|---|
| **Java 21 LTS Runtime** | Healthy | `openjdk version "21.0.13.1" 2026-11-17 LTS`, `javac 21.0.13.1`, `JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot\` |
| **Maven Build (`mvnw.cmd`)** | Healthy | Apache Maven `3.10.2`; `clean verify` exited `0` (`BUILD SUCCESS`) with zero `javac` errors and zero deprecation warnings (`-Dmaven.compiler.showDeprecation=true`) |
| **Flyway & MySQL 8 (`freshbulk_db`)** | Healthy | MySQL `8.0.46` listening on `:3306`; Flyway `11.14.1` validated all `13` migrations cleanly (`Schema freshbulk_db is up to date`); Hibernate `7.1.8.Final` `ddl-auto: validate` passed; `DevDataSeeder` seeded `6` categories and `20` products |
| **Backend Automated Tests** | Healthy | Surefire: `22 tests run, 0 failures, 0 errors, 0 skipped`; Failsafe `FreshBulkMySqlMigrationIT`: `1 skipped` (expects optional `TEST_DB_PASSWORD`) |
| **Frontend Lint, Tests & Build** | Healthy | `eslint .` passed (`0` errors); `vitest run` passed (`2` test files, `15/15` tests); `vite build` succeeded (`1,051.24 kB` bundle) |
| **Live Backend (`:8080`) & CORS** | Healthy | `GET /api/v1/health`, `/categories`, `/products`, `/products/featured`, `/prices/today` all returned HTTP `200` (`success=True`); CORS preflight from `http://localhost:5173` returned `200` with `Access-Control-Allow-Origin: http://localhost:5173` and `Access-Control-Allow-Credentials: true` |
| **Live Auth Smoke Check** | Verified (Earlier Run) | Before final `SecurityConfig` bean cleanup, `POST /api/v1/auth/register/customer` created a `PENDING` test customer (`success=True`) and unverified `POST /api/v1/auth/login` returned `403`; post-cleanup `Phase3AuthAndSecurityTest` verified full auth flow |
| **Live Frontend (`:5173`)** | Healthy | Vite server listening (`PID 8608`), HTTP `200` with React root (`#root`) |
| **Chrome DevTools UI Automation** | Blocked (Local Chrome Flag) | Browser subagent could not attach because Chrome remote debugging (`chrome://inspect/#remote-debugging` / `DevToolsActivePort`) is not enabled on this workstation |

---

## 2. Exact Startup & Verification Commands

```powershell
# 1. Check Java, Node, env keys, and ports (never prints secrets)
.\scripts\check-environment.ps1

# 2. Start Backend (loads backend\.env and prevents duplicate port 8080 instances)
.\scripts\start-backend.ps1

# 3. Start Frontend (port 5173)
.\scripts\start-frontend.ps1

# 4. Verify live backend APIs
.\scripts\check-health.ps1
```
