# Phase 8 Razorpay Integration Guide

## Backend Components
- **Configuration**: `PaymentProperties` (`app.payment.*`) and `RazorpayConfig` initialize `RazorpayClient` only when `PAYMENT_GATEWAY_ENABLED=true` and credentials are supplied.
- **Gateway Abstraction**: `RazorpayGatewayService` + `DefaultRazorpayGatewayService` wrap `com.razorpay:razorpay-java:1.4.10` calls (`createOrder`, `verifyPaymentSignature`, `verifyWebhookSignature`, `fetchPayment`, `fetchOrder`, `createRefund`).
- **Checkout Flow**:
  1. `POST /api/v1/checkout/quote` and `POST /api/v1/orders` validate `RAZORPAY_ONLINE` when gateway is enabled and record an initial `Payment` (`PENDING`, `expectedAmount`).
  2. `POST /api/v1/payments/razorpay/create-order` verifies reservation validity, allocates a `PaymentAttempt`, converts INR to exact paise, and returns `providerOrderId` + `razorpayKeyId` to React.
  3. React launches Razorpay Checkout via `loadRazorpayCheckoutScript()`.
  4. On checkout completion, `POST /api/v1/payments/razorpay/verify` verifies the HMAC signature, fetches payment capture status & paise amount from Razorpay API, updates `Payment` (`CAPTURED`) and `Order` (`CONFIRMED`, `PAID`), and generates the official PDF invoice.
- **Retries**: Expired or failed attempts can be retried safely via `POST /api/v1/payments/{id}/retry` without duplicating orders or reservations.

## Environment Variables (`backend/.env`)
```env
PAYMENT_GATEWAY_ENABLED=false
RAZORPAY_MODE=test
RAZORPAY_KEY_ID=rzp_test_...
RAZORPAY_KEY_SECRET=...
RAZORPAY_WEBHOOK_SECRET=...
PAYMENT_CURRENCY=INR
PAYMENT_EXPIRY_MINUTES=15
```
