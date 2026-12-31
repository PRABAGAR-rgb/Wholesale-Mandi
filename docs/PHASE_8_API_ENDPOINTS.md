# Phase 8 REST API Reference (`/api/v1`)

## Payments & Webhooks
- `POST /payments/razorpay/create-order` (`CUSTOMER`)
- `POST /payments/razorpay/verify` (`CUSTOMER`)
- `POST /payments/{id}/retry` (`CUSTOMER`)
- `POST /payments/razorpay/webhook` (`Public + X-Razorpay-Signature`)
- `GET /payments/my`, `GET /payments/{id}/status`, `GET /orders/{orderId}/payments`
- `GET /admin/payments/gateway`, `GET /admin/payments/summary`, `POST /admin/payments/{id}/reconcile`, `GET /admin/payments/reconciliation`

## Refunds
- `POST /refunds`, `GET /refunds/my`
- `GET /admin/refunds`, `POST /admin/refunds/{id}/approve`, `POST /admin/refunds/{id}/reject`, `POST /admin/refunds/{id}/process`

## Invoices, Credit Notes & GST
- `GET /invoices/my`, `GET /invoices/{id}`, `GET /orders/{orderId}/invoice`, `GET /invoices/{id}/download`, `POST /invoices/{id}/email`, `GET /invoices/credit-notes/my`
- `GET /admin/invoices`, `POST /admin/invoices/generate/{orderId}`, `POST /admin/invoices/{id}/credit-notes`, `GET /admin/invoices/credit-notes`
- `GET /admin/tax-settings`, `PUT /super-admin/tax-settings` (`SUPER_ADMIN`), `GET /admin/tax-rates/{productId}`, `POST /admin/tax-rates`

## Delivery, Tracking, OTP & COD Settlements
- Public: `GET /delivery/zones`, `GET /delivery/slots`, `POST /delivery/check-serviceability`, `POST /delivery/calculate-charge`
- Customer Tracking & OTP: `GET /orders/{orderId}/tracking`, `GET /orders/track/{orderNumber}`, `POST /orders/{orderId}/delivery-otp/generate`
- Delivery Partner: `GET|PUT /delivery-partner/profile`, `GET /delivery-partner/deliveries`, `GET /delivery-partner/deliveries/{id}`, `POST /delivery-partner/deliveries/{id}/status`, `POST /delivery-partner/deliveries/{id}/location`, `POST /delivery-partner/deliveries/{id}/verify-otp`, `POST /delivery-partner/deliveries/{id}/collect-cod`, `GET /delivery-partner/cod-collections`, `GET /delivery-partner/cod-settlements`
- Admin Dispatch & COD: `GET /admin/deliveries`, `GET /admin/deliveries/{id}`, `POST /admin/deliveries/order/{orderId}/create`, `POST /admin/deliveries/{id}/assign`, `POST /admin/deliveries/{id}/reschedule`, `POST /admin/deliveries/{id}/admin-override-complete`, `GET /admin/deliveries/reports`, `GET /admin/delivery-partners`, `GET /admin/delivery-partners/available`, `PATCH /admin/delivery-partners/{profileId}`, `GET /admin/cod-collections/unsettled`, `GET /admin/cod-settlements`, `POST /admin/cod-settlements`
