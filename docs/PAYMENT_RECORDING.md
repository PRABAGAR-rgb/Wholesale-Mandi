# Manual Payment Recording & Aging (`AWM-PAY-YYYYMMDD-000001`)

- **Controller**: `BusinessPaymentController` (`/api/v1/admin/payments/**`), plus Customer `/api/v1/customer/payments` and Supplier `/api/v1/supplier/payments`.
- **Methods Supported**: `CASH`, `BANK_TRANSFER`, `UPI_MANUAL`, `CHEQUE`.
- **Controls**:
  - Unique `externalReference` duplicate guard (`409 Conflict` on duplicate UTR / cheque reference).
  - Supports immediate confirmation or `PENDING_VERIFICATION` → `CONFIRMED` approval, with optional order / purchase-order allocations (`payment_allocations`).
  - Reversing a confirmed payment appends an immutable `REVERSAL` entry on the customer or supplier ledger and restores receivables/payables.
- **Aging Report (`GET /api/v1/admin/payments/aging`)**: Classifies open receivables/payables into `NOT_YET_DUE`, `1_TO_15_DAYS`, `16_TO_30_DAYS`, `31_TO_60_DAYS`, and `OVER_60_DAYS`.
