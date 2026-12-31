# FreshBulk Session & Token Security

## Server-Side Session Store (`auth_sessions`)

Created in [V14__create_auth_sessions_and_permissions.sql](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/resources/db/migration/V14__create_auth_sessions_and_permissions.sql) and modeled by [AuthSession.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/entity/AuthSession.java):

- `session_identifier`: Public opaque session UUID (`sid`) embedded in the JWT and bound via `X-Auth-Session-Id`.
- `client_instance_id`: Per-tab client instance UUID bound via `X-Tab-Instance-Id`.
- `refresh_token_hash` & `previous_refresh_token_hash`: SHA-256 hashes of opaque 48-byte refresh secrets (raw refresh tokens are never stored in DB or exposed in JSON responses).
- `status`: `ACTIVE`, `REVOKED`, `EXPIRED`, or `COMPROMISED`.
- `expires_at`, `last_activity_at`, `replaced_at`, `revoked_at`, `revocation_reason`, `ip_address`, `browser_label`, `device_summary`.

## JWT Claims & Validation

Issued by [JwtService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/JwtService.java) using HMAC-SHA signing from `JWT_SECRET`:

```json
{
  "sub": "<user-id>",
  "sid": "<session-identifier>",
  "jti": "<unique-token-id>",
  "roles": ["CUSTOMER"],
  "iss": "freshbulk",
  "aud": "freshbulk-api",
  "iat": 0,
  "exp": 0
}
```

On every authenticated request, [JwtAuthenticationFilter.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/security/JwtAuthenticationFilter.java) validates:
1. Signature, `iss` (`freshbulk`), `aud` (`freshbulk-api`), and expiration.
2. User account status (`ACTIVE`) and live DB roles/permissions via [CustomUserDetailsService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/security/CustomUserDetailsService.java).
3. Live `AuthSession` status (`ACTIVE`, not expired, not revoked) via `AuthSessionService.validateActiveSession(...)`.
4. Strict session ownership & binding:
   - `session.user.id == jwt.sub`
   - If `X-Auth-Session-Id` header is present, it must equal `jwt.sid`.
   - If `X-Tab-Instance-Id` header is present, it must equal `session.clientInstanceId`.

Any mismatch logs `SESSION_SUBSTITUTION_BLOCKED` (`BLOCKED`) to `security_audit_logs` and returns `401 Unauthorized`.

## Refresh Token Rotation & Replay Detection

Handled transactionally in [AuthSessionService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/AuthSessionService.java) using a pessimistic row lock (`findWithLockBySessionIdentifier`):

1. Verifies `clientInstanceId` matches `session.clientInstanceId`; mismatches log `SESSION_SUBSTITUTION_BLOCKED` and fail with `401`.
2. Checks `session.status == ACTIVE` and expiration.
3. Hashes presented `fb_rt_<sid>` cookie and checks if it matches `previousRefreshTokenHash`:
   - If matched, marks the session `COMPROMISED` (`revocationReason = "REFRESH_TOKEN_REPLAY"`), sets `revokedAt`, logs `REFRESH_TOKEN_REUSE_DETECTED` (`BLOCKED`), and returns `401` (`noRollbackFor = InvalidTokenException.class` preserves the revocation commit).
4. Rotates to a fresh 48-byte opaque token, shifts `refreshTokenHash` -> `previousRefreshTokenHash`, updates `lastActivityAt` & `expiresAt`, sets updated `fb_rt_<sid>` cookie, and issues a new access JWT.
5. Frontend single-flight coalescing (`refreshTabSession()` in [api.js](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/services/api.js) + `inflightRestorePromise` in [AuthContext.jsx](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/context/AuthContext.jsx)) prevents React `<StrictMode>` or simultaneous `401` interceptor retries from triggering false-positive replay collisions.

## CSRF Protection & Storage Policy

- **CSRF:** [SecurityConfig.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/config/SecurityConfig.java) enforces `CookieCsrfTokenRepository.withHttpOnlyFalse()` (`XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header) specifically on cookie-authenticated `POST` routes (`/api/v1/auth/refresh`, `/api/v1/auth/logout`, `/api/v1/auth/logout-all`).
- **CORS:** [CorsConfig.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/config/CorsConfig.java) allows credentials strictly from configured origins (`http://localhost:5173` in dev) and permits `X-Auth-Session-Id`, `X-Tab-Instance-Id`, `X-XSRF-TOKEN`, and `Authorization`.
- **Frontend Storage Hygiene:** `localStorage` never stores access tokens, refresh tokens, active roles, or authenticated user profiles; [authStorage.js](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/frontend/src/utils/authStorage.js) clears legacy shared keys (`freshbulk_access_token`, `freshbulk_refresh_token`, `freshbulk_user`, `accessToken`, `refreshToken`, `user`) on startup.
