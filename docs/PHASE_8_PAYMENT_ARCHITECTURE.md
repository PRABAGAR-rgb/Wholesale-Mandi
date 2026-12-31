# Phase 8 Payment Architecture — Arun Wholesale Mandi (FreshBulk)

## Overview
Phase 8 extends the FreshBulk wholesale platform with real online payment orchestration (`RAZORPAY_ONLINE`), strict server-side pricing validation, idempotent webhook ingestion, automated reconciliation, return-linked refunds, Indian GST compliance, PDF billing, and last-mile delivery dispatch.

## Supported Payment Methods
1. `RAZORPAY_ONLINE`: Online checkout via Razorpay Standard Checkout (UPI, Cards, NetBanking) using Test Mode by default (`app.payment.mode=test`).
2. `CASH_ON_DELIVERY`: Cash/UPI at delivery doorstep, tracked via `cod_collections` and batch `cod_settlements` without double-counting revenue.
3. `CREDIT`: Approved wholesale business credit terms reserved against customer `credit_limit`.

## Security & Financial Integrity Controls
- **No Trust in Client Amounts**: Checkout totals, bulk discounts, GST splits (`CGST`/`SGST`/`IGST`/`UTGST`), delivery charges, and Razorpay `amountInPaise` are strictly computed on the Spring Boot backend.
- **No Secrets in Frontend**: Only `RAZORPAY_KEY_ID` (public key) is passed in the checkout session payload. `RAZORPAY_KEY_SECRET` and `RAZORPAY_WEBHOOK_SECRET` stay strictly inside backend configuration/environment variables.
- **Idempotency**: Duplicate order submissions (`order_idempotency_keys`), duplicate webhook events (`payment_webhook_events.provider_event_id`), and duplicate refunds (`refunds.idempotency_key`) are safely deduplicated.
- **Inventory & Credit Safety**: Orders expire/release inventory cleanly if unpaid, while verified captures move payments to `CAPTURED`/`PAID` and trigger immediate official billing document generation (`InvoiceService`).
