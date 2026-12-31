# FreshBulk Email & OTP Security Design

## OTP Security Controls
- **CSPRNG Generation:** Six-digit OTPs are generated using `java.security.SecureRandom`.
- **Keyed HMAC Storage:** Because 6-digit OTPs have low entropy, [OtpService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/OtpService.java) stores `HmacSHA256(purpose + ":" + normalizedEmail + ":" + otp)` keyed with `MAIL_OTP_SECRET` (or domain-separated key derived from `JWT_SECRET` in dev) and compares digests with constant-time `MessageDigest.isEqual`.
- **Purpose Separation:** `EMAIL_VERIFICATION` and `PASSWORD_RESET` use separate HMAC inputs and separate tables/challenges, ensuring an email verification OTP can never authorize a password reset.
- **Brute-Force & Replay Protection:**
  - `10`-minute default OTP TTL.
  - `60`-second resend cooldown + sliding-window DB rate limiting per account and client IP.
  - Maximum `5` verification attempts per challenge under pessimistic row locking (`noRollbackFor = InvalidTokenException.class` persists increments even when throwing `401`).
  - Single-use consumption (`verified_at`, `used_at`, `otp_digest = null`, `invalidated_at`).

## Outbox Encryption, Redaction & Data Retention
- **Payload Encryption at Rest:** `email_outbox.protected_template_payload` is encrypted with AES-256-GCM (`PayloadCryptoService`).
- **OTP Redaction:** Once an OTP email is `SENT` or `EXPIRED`, `protected_template_payload` is overwritten with `"[REDACTED]"` so no OTP persists in database storage.
- **Sanitized Logging:** `email_logs` stores masked recipient references (`bu***@hotel.com`), sanitized error codes/summaries, and never stores OTP codes, reset tokens, or SMTP passwords.

## Transport & Access Security
- **Header Injection Guard:** [EmailService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailService.java) rejects `\r`, `\n`, and `\0` in subjects, recipient addresses, sender headers, and attachment filenames.
- **Attachment Restrictions:** Attachment size is capped (`5 MB` default) and restricted to `application/pdf`, `text/plain`, and `text/csv`.
- **Session Revocation:** Password reset and password change revoke all `auth_sessions` and `refresh_tokens` belonging strictly to the affected user while leaving unrelated accounts' tabs active.
- **RBAC:** Only `SUPER_ADMIN` can inspect email logs/statistics or trigger test/retry endpoints; no unauthenticated arbitrary email endpoint exists.
