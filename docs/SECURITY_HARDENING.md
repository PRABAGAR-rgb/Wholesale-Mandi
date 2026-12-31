# Phase 10 Security Hardening, MFA & Privacy Architecture

## 1. Security Hardening Controls
- **Zero Hardcoded Secrets:** All DB, JWT, Gmail SMTP, and Razorpay secrets load strictly via `.env` / OS environment variables. `ProductionConfigValidator` blocks staging/production startup if `JWT_SECRET` (<32 bytes) or `DB_PASSWORD` is absent.
- **Request Correlation & Safe Errors:** `RequestCorrelationFilter` binds `X-Request-ID` to SLF4J MDC and every `ApiResponse`. `GlobalExceptionHandler` strips internal stack traces and SQL causes from API responses.
- **Rate Limiting:** `AuthRateLimitService` guards login/registration/OTP in MySQL; `ApiRateLimitFilter` applies configurable sliding-window caps on `/api/v1/admin/reports/generate` (`10/min`), `/api/v1/admin/assistant/query` (`20/min`), and general APIs (`180/min`), returning HTTP `429` with `Retry-After: 60`.
- **File Uploads:** `LocalImageStorageService` enforces 5 MB size caps, magic-byte inspection (`JPG/PNG/WEBP`), image re-encoding (EXIF stripping), random UUID filenames, and path-traversal normalization guards.

## 2. Optional TOTP MFA (`TotpMfaService`, `MfaController`)
- Strictly opt-in (`users.mfa_enabled = false` for all existing accounts).
- Privileged roles (`SUPER_ADMIN`, `ADMIN`) can enroll via `POST /api/v1/account/mfa/enroll`, verify a live 6-digit RFC-6238 `HmacSHA1` code (`confirm`), receive 8 single-use recovery codes stored exclusively as SHA-256 hashes in `mfa_recovery_codes`, and disable safely via `disable`. TOTP secrets are encrypted via AES-256-GCM (`PayloadCryptoService`).

## 3. Privacy & Data Portability (`PrivacyService`, `PrivacyController`)
- Authenticated users can export a JSON snapshot (`/api/v1/account/privacy/export-data`) or request `DATA_EXPORT`, `DATA_CORRECTION`, or `ACCOUNT_DELETION`.
- Financial orders, GST invoices, and ledger entries are explicitly preserved to maintain statutory accounting audit trails.
