# FreshBulk Email & Account REST API Reference

All responses wrap payloads inside `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`).

## 1. Public Authentication Email Endpoints

| Method | Path | Purpose | Security |
|---|---|---|---|
| `POST` | `/api/v1/auth/email/verify` | Verify email via 6-digit OTP (`email`, `otp`) or `token` | Public; rate-limited per IP & account; max 5 attempts |
| `POST` | `/api/v1/auth/email/resend` | Resend 6-digit verification OTP (`email`) | Public; 60s cooldown + rate limit + anti-enumeration |
| `POST` | `/api/v1/auth/verify-email` | Legacy link token confirmation (`token`) | Public |
| `POST` | `/api/v1/auth/resend-verification` | Legacy resend alias (`email`) | Public |
| `POST` | `/api/v1/auth/forgot-password` | Request 6-digit password reset OTP (`email`) | Public; 60s cooldown + anti-enumeration generic response |
| `POST` | `/api/v1/auth/verify-reset-otp` | Verify 6-digit reset OTP and receive single-use `resetToken` | Public; max 5 attempts + purpose separation |
| `POST` | `/api/v1/auth/reset-password` | Set new password (`resetToken` or `token`, `newPassword`, `confirmPassword`) | Public; single-use; revokes all user sessions |
| `GET` | `/api/v1/auth/invitation/validate?token=...` | Validate invited Admin token and return masked email | Public |
| `POST` | `/api/v1/auth/invitation/accept` | Activate invited Admin by setting personal password | Public; single-use token |

## 2. Authenticated Account Endpoints (`/api/v1/account`)

Requires valid tab-scoped Bearer JWT + `X-Auth-Session-Id` + `X-Tab-Instance-Id`.

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/account/notification-preferences` | Retrieve caller's notification preferences (auto-creates defaults if absent) |
| `PATCH` | `/api/v1/account/notification-preferences` | Update `loginAlertEnabled`, `promotionalEmailEnabled`, `marketPriceAlertEnabled`, `productAvailabilityAlertEnabled` |
| `POST` | `/api/v1/account/change-password` | Update password, revoke all caller sessions, clear tab cookie, queue `password-changed` email |

## 3. Super Admin Email Endpoints (`/api/v1/super-admin/email`)

Requires `ROLE_SUPER_ADMIN` and granular `PERM_VIEW_PLATFORM_REPORTS` (GETs) or `PERM_MANAGE_PLATFORM_SETTINGS` (POSTs).

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/super-admin/email/status` | Sanitized SMTP & OTP policy status (never returns `MAIL_PASSWORD` or HMAC/AES secrets) |
| `GET` | `/api/v1/super-admin/email/statistics` | Real counts (`totalEmails`, `sentCount`, `pendingCount`, `failedCount`, `expiredCount`, `smtpAcceptanceRatePercent`, `byType`) |
| `GET` | `/api/v1/super-admin/email/logs` | Paginated `EmailLogDto` filterable by `status`, `emailType`, `fromDate`, `toDate`, `search` |
| `POST` | `/api/v1/super-admin/email/test` | Confirmed, rate-limited test email dispatch restricted to `MAIL_ALLOWED_TEST_RECIPIENTS` (or caller's own email) |
| `POST` | `/api/v1/super-admin/email/logs/{id}/retry` | Retry eligible failed non-OTP email jobs; rejects expired OTP jobs |
