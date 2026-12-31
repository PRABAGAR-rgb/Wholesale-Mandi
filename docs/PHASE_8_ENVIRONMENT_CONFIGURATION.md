# Phase 8 Environment Configuration Reference

Add or update the following keys in `backend/.env` (placeholders are maintained in `backend/.env.example`):

| Variable | Default / Example | Purpose |
|---|---|---|
| `PAYMENT_GATEWAY_ENABLED` | `false` | Enables or disables Razorpay online payment initiation |
| `RAZORPAY_MODE` | `test` | `test` for sandbox/UAT; `live` only for production |
| `RAZORPAY_KEY_ID` | *(empty)* | Public Razorpay Key ID (safe to share with frontend checkout) |
| `RAZORPAY_KEY_SECRET` | *(empty)* | Server-only API secret for signature checks & API calls |
| `RAZORPAY_WEBHOOK_SECRET` | *(empty)* | Server-only webhook HMAC secret |
| `PAYMENT_CURRENCY` | `INR` | Enforced currency code |
| `PAYMENT_EXPIRY_MINUTES` | `15` | Checkout attempt expiration window |
| `PAYMENT_RECONCILIATION_CRON` | `0 */30 * * * *` | Scheduled gateway reconciliation cadence |
| `DELIVERY_OTP_EXPIRY_MINUTES` | `180` | Delivery OTP validity window |
| `DELIVERY_OTP_MAX_ATTEMPTS` | `5` | Max failed OTP attempts before invalidation |
| `DELIVERY_OTP_RESEND_COOLDOWN_SECONDS` | `60` | Minimum cooldown between OTP regenerations |
| `DELIVERY_OTP_SECRET` | *(empty)* | HMAC secret key used to hash delivery OTPs |
| `INVOICE_STORAGE_DIR` | `./invoices` | Filesystem folder for generated A4 invoice PDFs |
| `DELIVERY_PROOF_DIR` | `./uploads/delivery-proofs` | Filesystem folder for POD archival |
