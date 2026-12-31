# FreshBulk Authentication Architecture (Phase 3)

## 1. Overview

FreshBulk uses **stateless JWT Bearer access tokens** paired with **cryptographically random opaque refresh tokens** stored as SHA-256 hashes in MySQL (`refresh_tokens`) and delivered via `HttpOnly` cookies (`freshbulk_refresh_token`).

- **Access Token Lifetime:** `900` seconds (15 minutes, configurable via `JWT_ACCESS_EXPIRATION_SECONDS`). Stored **only in React memory** (never in `localStorage` or `sessionStorage`).
- **Refresh Token Lifetime:** `604800` seconds (7 days, configurable via `REFRESH_TOKEN_EXPIRATION_SECONDS`). Stored in an `HttpOnly` cookie scoped to `/api/v1/auth` with `SameSite=Lax` (dev) / `SameSite=Strict` + `Secure` (prod).
- **CSRF Protection:** `CookieCsrfTokenRepository` (`XSRF-TOKEN` + `X-XSRF-TOKEN` header) enforced on cookie-authenticated endpoints (`/api/v1/auth/refresh`, `/api/v1/auth/logout`, `/api/v1/auth/logout-all`).

---

## 2. Login & Token Issuance Sequence

```mermaid
sequenceDiagram
    actor User
    participant React as React SPA (Memory)
    participant API as AuthController / AuthService
    participant Rate as AuthRateLimitService (MySQL)
    participant Auth as AuthenticationManager (BCrypt)
    participant DB as MySQL (users, refresh_tokens, audit)

    User->>React: Submit email + password
    React->>API: POST /api/v1/auth/login (withCredentials)
    API->>Rate: Check LOGIN:<email_ip> and LOGIN_IP:<ip>
    API->>Auth: authenticate(email, password)
    Auth->>DB: Load user + verify SHA-256+BCrypt hash
    alt Invalid credentials
        API->>DB: Record LOGIN_FAILURE audit + increment rate limit
        API-->>React: 401 Invalid email or password
    else Valid password, unverified/pending/suspended
        API->>DB: Record LOGIN_FAILURE (BLOCKED) audit
        API-->>React: 403 EMAIL_NOT_VERIFIED / ACCOUNT_PENDING_APPROVAL
    else Active & approved
        API->>DB: Update last_login_at, issue refresh token hash, audit LOGIN_SUCCESS
        API-->>React: 200 OK + accessToken JSON + Set-Cookie: freshbulk_refresh_token (HttpOnly)
    end
```

---

## 3. Registration & Email Verification Sequence

```mermaid
sequenceDiagram
    actor User
    participant React as React Registration Flow
    participant Auth as AuthService
    participant Verif as EmailVerificationService
    participant Mail as EmailService (SMTP)
    participant DB as MySQL

    User->>React: Complete 4-step registration
    React->>Auth: POST /api/v1/auth/register/{customer|supplier|delivery-partner}
    Auth->>DB: Create User(PENDING) + UserRole + Profile (single transaction)
    Auth->>Verif: Generate 24h opaque token (store SHA-256 hash)
    Verif->>Mail: Dispatch verification link (/verify-email?token=...)
    Auth-->>React: 201 Created (verificationEmailDispatched flag)
    User->>React: Open /verify-email and click Confirm
    React->>Verif: POST /api/v1/auth/verify-email
    Verif->>DB: Mark token used, email_verified=true (Customer -> ACTIVE; Supplier/Delivery -> PENDING approval)
```

---

## 4. Refresh Token Rotation & Reuse Detection

```mermaid
sequenceDiagram
    participant React as Axios Interceptor (Single-Flight)
    participant Ctrl as AuthController (/refresh)
    participant Service as RefreshTokenService
    participant DB as MySQL (refresh_tokens)

    React->>Ctrl: POST /api/v1/auth/refresh (HttpOnly Cookie + X-XSRF-TOKEN)
    Ctrl->>Service: rotateRefreshToken(rawToken)
    Service->>DB: SELECT ... FOR UPDATE (PESSIMISTIC_WRITE)
    alt Token valid & unrevoked
        Service->>DB: Revoke current token, create replacement in same token_family_id
        Service-->>Ctrl: New accessToken + new rawRefreshToken
        Ctrl-->>React: 200 OK + Set-Cookie (rotated token)
    else Token already revoked within 5s grace window
        Service-->>Ctrl: 401 Concurrent refresh in progress (family preserved)
    else Token replayed outside grace window
        Service->>DB: Revoke ENTIRE token_family_id + log REFRESH_TOKEN_REUSE_DETECTED
        Ctrl-->>React: 401 + Clear Refresh Cookie
    end
```

---

## 5. Supplier & Delivery Partner Approval Sequence

```mermaid
sequenceDiagram
    actor Applicant as Supplier / Delivery Applicant
    actor Admin as Admin / Super Admin
    participant API as AdminUserController
    participant DB as MySQL (profiles, users, notifications, audit)

    Applicant->>API: Register + Verify Email (accountStatus stays PENDING)
    Admin->>API: GET /api/v1/admin/suppliers/pending
    Admin->>API: PATCH /api/v1/admin/suppliers/{id}/approve
    API->>DB: Verify email_verified=true, set verificationStatus=APPROVED, user.accountStatus=ACTIVE
    API->>DB: Create internal notification + SUPPLIER_APPROVED audit log
    API-->>Admin: 200 OK
```

---

## 6. Super Admin Bootstrap & Admin Invitations

- **Super Admin Bootstrap (`SuperAdminInitializer`):** Disabled by default (`SUPER_ADMIN_BOOTSTRAP_ENABLED=false`). When explicitly enabled with `SUPER_ADMIN_EMAIL` and `SUPER_ADMIN_PASSWORD` (>= 12 chars), creates the first `SUPER_ADMIN` idempotently under a `roles` row lock, sets `password_change_required = true`, and logs `SUPER_ADMIN_INITIALIZED`. Set `SUPER_ADMIN_BOOTSTRAP_ENABLED=false` immediately afterward.
- **Admin Invitation (`POST /api/v1/super-admin/admins`):** Only `SUPER_ADMIN` can invite an `ADMIN`. Creates a `PENDING` user with a non-usable random secret and sends a single-use 24-hour activation token (`/reset-password?token=...&mode=activate`) so administrators set their own password.
