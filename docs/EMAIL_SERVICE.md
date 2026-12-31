# FreshBulk Email Service Architecture

## Overview

**Arun Wholesale Mandi (FreshBulk)** implements an asynchronous, transactional outbox-backed email service built on Spring Boot Mail (`JavaMailSender`), Thymeleaf HTML email templates, HMAC-protected 6-digit OTPs, AES-GCM encrypted outbox payloads, exponential retry scheduling, user notification preferences, and Super Admin delivery observability.

## Key Components

- **Configuration & Transport:** [MailConfig.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/config/MailConfig.java), [AsyncConfig.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/config/AsyncConfig.java), [EmailService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailService.java), [EmailTemplateService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailTemplateService.java)
- **OTP & Cryptography:** [OtpService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/OtpService.java) (`SecureRandom` + keyed `HmacSHA256`), [PayloadCryptoService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/PayloadCryptoService.java) (`AES/GCM/NoPadding`)
- **Transactional Outbox & Retry:** [EmailOutboxService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailOutboxService.java), [EmailRetryService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailRetryService.java), [EmailRetryScheduler.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/scheduler/EmailRetryScheduler.java)
- **Domain Integration:** [EmailNotificationService.java](file:///d:/Whole Sale Vegetables/Arun Wholesale Mandi/backend/src/main/java/com/freshbulk/service/EmailNotificationService.java), [EmailVerificationService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailVerificationService.java), [PasswordResetService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/PasswordResetService.java), [NotificationPreferenceService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/NotificationPreferenceService.java), [EmailAdminService.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/EmailAdminService.java)
- **Database Schema (`V15__create_email_service_tables.sql`):**
  - Extended `email_verification_tokens` (`otp_digest`, `attempt_count`, `invalidated_at`)
  - Extended `password_reset_tokens` (`otp_digest`, `reset_token_hash`, `attempt_count`, `invalidated_at`, `purpose`)
  - Added `email_outbox`, `email_logs`, and `notification_preferences`

## Transactional Outbox & Retry Lifecycle

1. Business actions (registration, password reset, approval, suspension, new login) persist domain changes **and** enqueue an encrypted `EmailOutbox` row + `EmailLog` (`PENDING`) inside the same DB transaction.
2. `TransactionSynchronization.afterCommit()` triggers bounded async execution (`emailTaskExecutor`, core=2, max=4, queue=100) only after the DB commit succeeds.
3. If `MAIL_ENABLED=false`, external SMTP is skipped, the job transitions to `FAILED` (`MAIL_DISABLED`), and no false delivery success is reported.
4. Transient SMTP errors schedule exponential backoff retries (`next_attempt_at = now + retryDelaySeconds * 2^(attempt-1)` up to `maxRetryAttempts=3`); permanent recipient rejections (`550`, `551`, `553`, invalid syntax) stop retrying immediately.
5. Overdue OTP jobs (`expires_at <= now`) transition to `EXPIRED`, redact `protected_template_payload`, and are never sent after expiration.
6. [EmailRetryScheduler.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/scheduler/EmailRetryScheduler.java) sweeps due retries, expires overdue OTPs, and recovers stale `PROCESSING` locks older than 5 minutes.

## Development vs Production Modes

- **Development Mode (`MAIL_ENABLED=false`):** API calls succeed cleanly without external SMTP timeouts; outbox jobs and sanitized audit/email logs record exact non-dispatched status (`MAIL_DISABLED`). Automated tests use GreenMail mock SMTP (`EmailServiceAndWorkflowTest`).
- **Production Mode (`SPRING_PROFILES_ACTIVE=prod` & `MAIL_ENABLED=true`):** `MailConfig.validateConfiguration()` fails fast on startup if `MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD`, or `MAIL_FROM_ADDRESS` is blank.
