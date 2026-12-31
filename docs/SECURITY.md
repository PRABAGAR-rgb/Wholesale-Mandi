# FreshBulk Security Architecture & Hardening Guide (Phase 3)

## 1. Threat Controls Implemented

- **SQL Injection:** Parameterized JPQL and derived Spring Data JPA queries across all repositories; zero string-concatenated SQL.
- **Password Storage & Long Passwords:** `Sha256PreHashingBCryptPasswordEncoder` applies SHA-256 + Base64 pre-hashing before `BCryptPasswordEncoder(12)`, preventing BCrypt's 72-byte silent truncation on long passphrases while preserving BCrypt salt and adaptive cost.
- **JWT Tampering & Privilege Drift:** HS256 keys (>= 256 bits) from `JWT_SECRET`, explicit `HS256` algorithm check, `iss` (`freshbulk`) and `aud` (`freshbulk-api`) verification, short 15-minute access lifetime, and **live server-side DB lookup** in `JwtAuthenticationFilter` so suspended/blocked accounts and revoked roles take effect immediately.
- **Token Theft & Replay:** Access tokens are stored **only in React memory** (never `localStorage`). Refresh tokens are 48-byte `SecureRandom` opaque tokens stored as SHA-256 hashes in `refresh_tokens`, delivered in `HttpOnly` cookies, rotated on every use, and protected by token-family revocation upon reuse detection.
- **CSRF Protection:** Cookie-authenticated endpoints (`/api/v1/auth/refresh`, `/api/v1/auth/logout`, `/api/v1/auth/logout-all`) require `X-XSRF-TOKEN` matching `XSRF-TOKEN` via Spring Security's `CookieCsrfTokenRepository`, alongside credentials-aware explicit-origin CORS (`FRONTEND_URL`).
- **Brute-Force & Account Enumeration:** Persistent `auth_rate_limits` table throttles repeated failed logins (per email+IP and per IP) as well as verification resend and forgot-password requests (returning HTTP `429`). Login returns generic `"Invalid email or password"` on wrong email or wrong password; `/forgot-password` and `/resend-verification` return generic responses regardless of email existence.
- **IDOR & Mass Assignment:** Explicit DTOs (`UpdateProfileRequest`, `UpdateBusinessProfileRequest`) whitelist mutable fields; `AddressService`, `RefreshTokenService`, and `NotificationService` query strictly by `(resourceId, authenticatedUserId)`.
- **Open Redirect Prevention:** `sanitizeRedirectPath` restricts post-login redirects to safe relative paths starting with `/` (blocking `//`, `/\`, and schemes).
- **Security Headers:** `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, and `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'`.

---

## 2. Deployment & Cookie Requirements

- **Same-Site (Recommended Production):** Host SPA and API under the same parent site (e.g., `app.freshbulk.example` and `api.freshbulk.example` or `/api` reverse proxy) over **HTTPS** with `COOKIE_SECURE=true`, `COOKIE_SAME_SITE=Strict` (or `Lax`), and `FRONTEND_URL` set to the exact HTTPS origin.
- **Cross-Site Production:** Requires HTTPS, `COOKIE_SECURE=true`, `COOKIE_SAME_SITE=None`, and explicit `FRONTEND_URL` (wildcard `*` is disallowed).
- **Audit Log Retention:** `security_audit_logs` minimizes personal data (stores `user_id`, event type/status, IP, truncated User-Agent, and non-secret descriptions—never passwords or raw tokens). Archive or purge logs older than your compliance retention window (e.g., 180–365 days) via scheduled batch jobs in production.

---

## 3. Known Security Limitations (Phase 3 Scope)

- External CDN/WAF edge rate limiting (e.g., Cloudflare / NGINX) is still recommended in front of Spring Boot in production alongside `auth_rate_limits`.
- Email delivery requires configuring `MAIL_ENABLED=true` and valid SMTP credentials (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`).
- This document describes implemented controls; an independent security review/penetration test is recommended before production launch.
