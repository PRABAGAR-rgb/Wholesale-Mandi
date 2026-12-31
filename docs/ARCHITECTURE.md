# FreshBulk Architecture (Phase 1)

## 1. System Overview

FreshBulk follows a decoupled client-server architecture:

1. **Frontend (`frontend/`)**: Single-page React application bundled with Vite, styled using Tailwind CSS v4, and routed via React Router DOM. Communicates with the backend over HTTPS/HTTP REST using a centralized Axios instance (`src/services/api.js`).
2. **Backend (`backend/`)**: Stateless Spring Boot 3.5 REST API built on Java 21 LTS following layered architecture (`Controller -> Service -> Repository -> Database`).
3. **Database (`database/`)**: MySQL 8 (`freshbulk_db`) with Hibernate configured in `validate` mode and Flyway enabled for versioned schema migrations starting in Phase 2.

---

## 2. Backend Layering & Conventions

- `config/`: Cross-cutting configuration (`CorsConfig`, `SecurityConfig`, `OpenApiConfig`).
- `controller/`: HTTP endpoint mapping and response wrapping (`HealthController`).
- `service/`: Business and health-check orchestration (`HealthService`).
- `repository/`, `entity/`, `security/`, `enums/`, `util/`: Reserved Phase 1 packages ready for Phase 2 domain modeling and JWT filters.
- `dto/`: Standardized `ApiResponse<T>` envelope and `HealthResponse`.
- `exception/`: `GlobalExceptionHandler` ensuring consistent error payloads without leaking internal stack traces or credentials.

### Security & CORS Design

- Stateless session management (`SessionCreationPolicy.STATELESS`).
- Form login and HTTP Basic disabled; CSRF disabled for token-based API readiness.
- Public access limited to `/api/v1/health`, `/actuator/health`, `OPTIONS /**`, and (when `app.swagger.enabled=true` in `dev`) Swagger/OpenAPI endpoints.
- All other endpoints default to authenticated-only (returning HTTP `401` JSON).
- Explicit origin allowlist read from `FRONTEND_URL` (no `*` wildcard with credentials).

---

## 3. Frontend Architecture

- `components/common/`: Reusable UI primitives (`Button`, `Loader`, `ErrorMessage`, `BackendStatusBadge`).
- `components/layout/`: Shell layout (`Navbar`, `Footer`, `MainLayout`).
- `components/products/`: Domain cards (`ProductCard` with image fallback).
- `pages/`: Route-level pages (`Home`, `Products`, `Categories`, `MarketPrices`, `About`, `Contact`, `Login`, `Register`, `Cart`, `NotFound`).
- `services/`: Axios API client (`api.js`) and `healthService.js`.
- `hooks/`: `useBackendHealth` powering the dev-only status badge.
- `data/`: Phase 1 static demonstration catalog and sample chart trend data (`sampleProducts.js`).
