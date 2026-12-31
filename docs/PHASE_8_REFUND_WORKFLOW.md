# Phase 8 Refund Workflow & Financial Integrity

## Supported Refund Scopes
- **Full Refunds**: Full refund of a captured `RAZORPAY_ONLINE`, `CASH_ON_DELIVERY`, or `CREDIT` payment.
- **Partial Refunds**: Multiple partial refunds allowed as long as cumulative sum (`REQUESTED + APPROVED + PROCESSING + PROCESSED`) never exceeds the captured payment amount.

## Workflow States
`REQUESTED` → `APPROVED` (Admin) → `PROCESSED` (executes Razorpay SDK `payments.refund()` for online orders or marks offline refund settlement complete). Rejected requests transition to `REJECTED` with mandatory justification.

## Automatic Accounting Side Effects
When a refund transitions to `PROCESSED`:
1. Updates `payments.refunded_amount` and transitions payment & order `paymentStatus` to `PARTIALLY_REFUNDED` or `REFUNDED`.
2. Issues an official `CreditNote` (`AWM-CN/26-27/xxxxxx`) linked to the original `Invoice`, proportionally reversing taxable amount and `CGST`/`SGST`/`IGST`.
3. Dispatches customer email (`REFUND_PROCESSED`) and in-app notification.
