# Phase 8 Delivery Confirmation OTP & Proof of Delivery

## Cryptographic Security Design
- Generated via `java.security.SecureRandom` (6 numeric digits).
- Stored exclusively as an `HMAC-SHA256` hash (`delivery_otps.otp_hash`) keyed by `DELIVERY_OTP_SECRET`.
- Raw OTPs are never logged or exposed in partner API payloads.
- Enforces configurable expiry (`app.delivery.otp-expiry-minutes=180`), max failed attempts (`app.delivery.otp-max-attempts=5`), and resend cooldown (`app.delivery.otp-resend-cooldown-seconds`).

## Verification & Admin Override
1. Transitioning to `OUT_FOR_DELIVERY` issues a fresh OTP directly to the customer via email & customer-private notification.
2. Owning customer can also view/regenerate OTP exclusively at `POST /api/v1/orders/{orderId}/delivery-otp/generate`.
3. Delivery partner enters customer OTP at `POST /api/v1/delivery-partner/deliveries/{id}/verify-otp` -> creates `delivery_proofs` (`OTP_VERIFIED`) and sets `Delivery` & `Order` to `DELIVERED`.
4. For COD orders, COD cash collection must be recorded BEFORE OTP completion is accepted.
5. `ADMIN`/`SUPER_ADMIN` with `PERM_OVERRIDE_DELIVERY_OTP` may complete via `/admin/deliveries/{id}/admin-override-complete` with mandatory audit justification.
