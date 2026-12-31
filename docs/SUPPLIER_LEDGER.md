# Supplier Account Ledger (`supplier_ledger_entries`)

- **Model**: Append-only payable ledger (`ACCEPTED_PURCHASE`, `SUPPLIER_PAYMENT`, `PURCHASE_RETURN`, `SUPPLIER_CREDIT_NOTE`, `ADJUSTMENT`, `REVERSAL`).
- **Recognition**:
  - Creating a Purchase Order records zero payable.
  - `ACCEPTED_PURCHASE` recognizes payable strictly for `acceptedGoodsValue` when a `GoodsReceipt` is recorded (`GoodsReceiptService` → `SupplierLedgerService.postAcceptedGoodsPayable`).
  - Manual payouts post `SUPPLIER_PAYMENT`; supplier returns post `PURCHASE_RETURN`; corrections use immutable `REVERSAL` entries.
- **Endpoints**: Admin `GET|POST /api/v1/admin/ledgers/suppliers/**` and Supplier self-scoped `GET /api/v1/supplier/ledger`.
