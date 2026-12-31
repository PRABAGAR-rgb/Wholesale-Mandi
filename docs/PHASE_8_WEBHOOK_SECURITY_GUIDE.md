# Phase 8 Webhook Security & Reconciliation Guide

## Webhook Endpoint (`POST /api/v1/payments/razorpay/webhook`)
- Accepts the raw JSON request body (`@RequestBody String rawPayload`) alongside `X-Razorpay-Signature` and `X-Razorpay-Event-Id`.
- **Signature Verification**: Rejects any request failing `Utils.verifyWebhookSignature(rawPayload, signature, webhookSecret)` with `401 Unauthorized` before touching business entities.
- **CSRF Handling**: CSRF cookie checks apply strictly to cookie-based auth routes; server-to-server webhook delivery relies on cryptographic HMAC webhook signatures.
- **Idempotency & Redaction**: Stores verified events in `payment_webhook_events` keyed by `provider_event_id` (`uk_pwe_provider_event`). Card/VPA/contact/email attributes are redacted prior to audit persistence.
- **Handled Events**: `payment.captured`, `order.paid`, `payment.authorized`, `payment.failed`, `refund.created`, `refund.processed`, `refund.failed`.

## Automated & Manual Reconciliation
- **Scheduler**: `PaymentReconciliationService.scheduledReconciliation()` checks pending/created Razorpay payments via cron (`app.payment.reconciliation-cron`).
- **Admin On-Demand**: `POST /api/v1/admin/payments/{id}/reconcile` inspects live Razorpay order & payment states, auto-syncs delayed captures (`DELAYED_CAPTURE_SYNCED`), flags amount discrepancies (`AMOUNT_MISMATCH`), or marks expired checkout attempts (`EXPIRED_UNPAID`).
- **Audit Log**: View history via `GET /api/v1/admin/payments/reconciliation` and Admin UI `/admin/payment-reconciliation`.
