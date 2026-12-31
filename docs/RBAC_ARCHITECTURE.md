# FreshBulk RBAC Architecture

## Overview

**Arun Wholesale Mandi (FreshBulk)** implements server-authoritative Role-Based Access Control (RBAC) combining:

- **Database-backed roles & granular permissions** (`roles`, `user_roles`, `permissions`, `role_permissions`) via Flyway migration `V14__create_auth_sessions_and_permissions.sql`.
- **Method-level & URL-level Spring Security authorization** (`@EnableMethodSecurity` in [SecurityConfig.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/config/SecurityConfig.java)).
- **Approval-gated operational authorities** (`ROLE_SUPPLIER_APPROVED`, `ROLE_DELIVERY_APPROVED`) resolved by [CustomUserDetails.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/security/CustomUserDetails.java) and [PermissionService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/PermissionService.java).
- **Tab-scoped React RBAC guards** ([RoleRoute.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/routes/RoleRoute.jsx), [PermissionRoute.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/routes/PermissionRoute.jsx), [usePermissions.js](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/hooks/usePermissions.js)) synchronized strictly from backend `/auth/login`, `/auth/refresh`, and `/auth/me` responses.

## Roles

Five core platform roles exist in `roles`:

| Role | Purpose | Public Self-Registration | Approval Gate |
|---|---|---|---|
| `SUPER_ADMIN` | Full platform, administrator, audit log, and session governance | No | Environment bootstrap only (`SuperAdminInitializer`) |
| `ADMIN` | Customer, supplier, and delivery partner operations & approvals | No | Created by `SUPER_ADMIN` |
| `CUSTOMER` | Wholesale buyers (hotels, restaurants, retailers, supermarkets, vendors, catering) | Yes (`/api/v1/auth/register/customer`) | Email verification |
| `SUPPLIER` | Farmers and wholesale vegetable suppliers | Yes (`/api/v1/auth/register/supplier`) | Email verification + Admin/Super Admin approval |
| `DELIVERY_PARTNER` | Logistics and order delivery staff | Yes (`/api/v1/auth/register/delivery-partner`) | Email verification + Admin/Super Admin approval |

## Authority Resolution Pipeline

1. **JWT Authentication Filter** ([JwtAuthenticationFilter.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/security/JwtAuthenticationFilter.java)) validates the JWT signature, issuer (`freshbulk`), audience (`freshbulk-api`), expiration, and `sid` claim against the live `auth_sessions` record via `AuthSessionService`.
2. **User & Permission Loading** ([CustomUserDetailsService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/security/CustomUserDetailsService.java)) loads live user roles from `users`/`user_roles` and resolves `PERM_<PERMISSION>` authorities from `role_permissions` via [PermissionService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/PermissionService.java).
3. **Approval Gates:** Pending or rejected suppliers/delivery partners do not receive operational permissions (`MANAGE_OWN_PRODUCTS`, `MANAGE_OWN_INVENTORY`, `MANAGE_ASSIGNED_DELIVERIES`) or `ROLE_SUPPLIER_APPROVED` / `ROLE_DELIVERY_APPROVED` authorities until approved.
4. **Access Denied Auditing:** When an authenticated user requests an unauthorized endpoint (`403 Forbidden`), [CustomAccessDeniedHandler.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/security/CustomAccessDeniedHandler.java) records an `UNAUTHORIZED_ACCESS_ATTEMPT` (`BLOCKED`) entry in `security_audit_logs` and leaves the caller's session intact.

## Privilege Escalation Safeguards

- Public registration endpoints strictly assign `CUSTOMER`, `SUPPLIER`, or `DELIVERY_PARTNER` on the server; client-supplied roles are ignored/rejected.
- `ADMIN` endpoints cannot create, modify, suspend, or assign `SUPER_ADMIN` privileges, nor access `/api/v1/super-admin/**`.
- The last active `SUPER_ADMIN` account is protected against deletion, suspension, or role removal.
- Customer resources (`/api/v1/wishlist/**`, `/api/v1/addresses/**`, `/api/v1/sessions/**`) verify record ownership against `SecurityUtils.getCurrentUserId()` at the service layer.

## Frontend Route & Navigation Alignment

- [RoleBasedRoute.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/routes/RoleBasedRoute.jsx) and [RoleRoute.jsx](file:///d:/Whole Sale Vegetables/Arun Wholesale Mandi/frontend/src/routes/RoleRoute.jsx) gate dashboard routes by backend-verified roles.
- [PermissionRoute.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/routes/PermissionRoute.jsx) enforces granular route permissions (e.g., `MANAGE_ADMINS`, `VIEW_PLATFORM_REPORTS`, `APPROVE_SUPPLIERS`, `MANAGE_USERS`, `MANAGE_OWN_WISHLIST`).
- Unauthorized authenticated access renders [AccessDenied.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/pages/AccessDenied.jsx) (`HTTP 403`) on `/unauthorized` and `/access-denied` without clearing the tab's active session.
- Accounts with multiple assigned roles see a tab workspace chooser in [Login.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/pages/auth/Login.jsx) powered by [roleRedirect.js](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/utils/roleRedirect.js).
