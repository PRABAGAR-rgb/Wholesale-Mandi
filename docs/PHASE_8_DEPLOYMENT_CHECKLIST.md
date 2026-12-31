# Phase 8 Production Deployment Checklist

- [ ] Verify MySQL 8 `freshbulk_db` applied migration `V20__phase8_payments_gst_invoices_delivery.sql` (`SELECT version, success FROM flyway_schema_history`).
- [ ] Configure real Razorpay keys (`RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`) in `backend/.env` before setting `PAYMENT_GATEWAY_ENABLED=true`.
- [ ] Keep `RAZORPAY_MODE=test` and Razorpay Test keys until UAT sign-off is complete.
- [ ] Configure a dedicated high-entropy `DELIVERY_OTP_SECRET` (minimum 32 random characters).
- [ ] Ensure `INVOICE_STORAGE_DIR` and `DELIVERY_PROOF_DIR` point to writable persistent volumes on the application host.
- [ ] If GST-registered, update Super Admin `/admin/gst-settings` with your legal entity name, 15-character GSTIN, state code, and configure HSN codes + GST slabs per taxable product.
- [ ] Configure Razorpay Dashboard Webhook pointing to `https://<your-domain>/api/v1/payments/razorpay/webhook` for `payment.captured`, `payment.failed`, `order.paid`, `refund.created`, `refund.processed`, and `refund.failed`.
