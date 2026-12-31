# FreshBulk Role Permissions & RBAC Matrix (Phase 3)

## 1. Five Platform Roles

1. **`SUPER_ADMIN`**: Highest-level governance role. Protected against deletion, suspension, or removal of the last active Super Admin. Cannot be registered publicly.
2. **`ADMIN`**: Operations administrator invited by `SUPER_ADMIN`. Manages customers, supplier/delivery approvals, and eligible accounts. Cannot create or modify `ADMIN` or `SUPER_ADMIN` accounts.
3. **`CUSTOMER`**: Wholesale vegetable buyer (`RETAILER`, `HOTEL`, `RESTAURANT`, `SUPERMARKET`, `VEGETABLE_VENDOR`, `CATERING`, `INDIVIDUAL`, `OTHER`). Activated upon email verification.
4. **`SUPPLIER`**: Farmer, mandi vendor, or wholesaler. Requires **both** email verification and Admin/Super Admin approval (`ROLE_SUPPLIER_APPROVED`) before accessing supplier operations.
5. **`DELIVERY_PARTNER`**: Logistics/delivery partner. Requires **both** email verification and Admin/Super Admin approval (`ROLE_DELIVERY_APPROVED`) before accessing delivery operations.

---

## 2. Authorization Matrix

| Feature / Endpoint | Super Admin | Admin | Customer | Supplier (Approved) | Delivery Partner (Approved) |
|---|---|---|---|---|---|
| Public Storefront & `/api/v1/health` | Yes | Yes | Yes | Yes | Yes |
| Own Profile (`/api/v1/profile/**`, `/api/v1/users/me`) | Yes | Yes | Yes | Yes | Yes |
| Own Addresses (`/api/v1/addresses/**`) | Yes | Yes | Yes | Yes | Yes |
| Own Notifications (`/api/v1/notifications/**`) | Yes | Yes | Yes | Yes | Yes |
| Super Admin Dashboard & APIs (`/api/v1/super-admin/**`) | Yes | No | No | No | No |
| Admin Dashboard & APIs (`/api/v1/admin/**`) | Yes | Yes | No | No | No |
| Customer Dashboard (`/api/v1/customer/**`) | No | No | Yes | No | No |
| Supplier Dashboard (`/api/v1/supplier/**`) | No | No | No | Yes | No |
| Delivery Dashboard (`/api/v1/delivery/**`) | No | No | No | No | Yes |
| Create / Manage Administrators | Yes | No | No | No | No |
| Approve / Reject Suppliers & Delivery Partners | Yes | Yes | No | No | No |
| View Security Audit Logs | Yes | No | No | No | No |

---

## 3. Enforcement Layers

1. **HTTP Filter Chain (`SecurityConfig`):** URL pattern rules + `JwtAuthenticationFilter` validating live DB `account_status == ACTIVE` and `password_change_required` restrictions.
2. **Method Security (`@EnableMethodSecurity` + `@PreAuthorize`):** Controller-level role and authority assertions.
3. **Service-Layer Ownership & Privilege Guards:** Ownership checks (`findByIdAndUserId`) on addresses, sessions, and notifications, plus last-Super-Admin and non-privileged target checks in `AdminUserService`.
4. **Frontend Route Guards (`ProtectedRoute`, `RoleBasedRoute`, `GuestRoute`):** UX routing guards that complement—never replace—backend enforcement.
