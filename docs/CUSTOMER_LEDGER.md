# Customer Account Ledger (`customer_ledger_entries`)

- **Model**: Strictly append-only (`OPENING_BALANCE`, `ORDER_INVOICE`, `PAYMENT`, `RETURN_CREDIT`, `ADJUSTMENT`, `CREDIT_NOTE`, `REVERSAL`). Entries are never deleted or overwritten; corrections append compensating `REVERSAL` entries linking `reversedEntryId`.
- **Recognition**:
  - `ORDER_INVOICE` debit is recorded upon `OrderStatus.DELIVERED` (for both `CREDIT` orders and unsettled balances) or settled simultaneously with COD receipts.
  - `PAYMENT` credit entries are posted when manual payments are confirmed.
  - `RETURN_CREDIT` reduces customer receivables upon completed return inspection.
- **Endpoints**: Admin `GET|POST /api/v1/admin/ledgers/customers/**` and Customer self-scoped `GET /api/v1/customer/ledger`.
