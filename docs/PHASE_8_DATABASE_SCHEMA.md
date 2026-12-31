# Phase 8 Database Schema (`V20__phase8_payments_gst_invoices_delivery.sql`)

## Altered Core Tables
- `payments`: `customer_id`, `payment_reference`, `payment_provider`, `provider_order_id`, `provider_payment_id`, `expected_amount`, `authorized_amount`, `captured_amount`, `refunded_amount`, `gateway_fee`, `failure_reason`, `verified_at`, `captured_at`, `expires_at`, `version`, updated `payment_method` / `payment_status` CHECK constraints.
- `orders`, `checkout_quotes`, `order_items`: `total_weight_kg`, `taxable_subtotal`, `cgst_amount`, `sgst_amount`, `igst_amount`, `utgst_amount`, `place_of_supply`, `hsn_code_snapshot`, `tax_classification_snapshot`.
- `invoices`: `document_type`, `financial_year`, `place_of_supply`, `business_gstin`, `customer_gstin`, `taxable_amount`, `cgst/sgst/igst/utgst`, `delivery_charge`, `terms_and_declarations`, `pdf_storage_path`, `emailed_at`, `version`.
- `delivery_partner_profiles`, `delivery_zones`, `delivery_slots`, `deliveries`: capacity, per-kg/km charges, tracking history, COD amounts, OTP/POD override references.

## 18 New Phase 8 Tables
1. `payment_attempts`
2. `payment_webhook_events`
3. `payment_reconciliation_records`
4. `refunds`
5. `refund_history`
6. `tax_configuration`
7. `product_tax_rates`
8. `invoice_items`
9. `invoice_number_sequences`
10. `credit_notes`
11. `delivery_assignments`
12. `delivery_status_history`
13. `delivery_location_updates`
14. `delivery_otps`
15. `delivery_proofs`
16. `cod_collections`
17. `cod_settlements`
18. `cod_settlement_allocations`
