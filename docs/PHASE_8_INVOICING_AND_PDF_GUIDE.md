# Phase 8 Invoicing, Credit Notes & Apache PDFBox Guide

## Legal Document Classification
`InvoiceService` selects the appropriate document type automatically from seller GST registration and line-item classifications:
- `COMMERCIAL_INVOICE`: Seller not GST-registered (`gst_registered=false`).
- `BILL_OF_SUPPLY`: Seller GST-registered and all items are `EXEMPT` / `NIL_RATED` (`AWM-BOS/26-27/000001`).
- `TAX_INVOICE`: Seller GST-registered and all items are `TAXABLE` (`AWM/26-27/000001`).
- `INVOICE_CUM_BILL_OF_SUPPLY`: Mixed basket containing both taxable and GST-exempt produce (`AWM-INV/26-27/000001`).
- `CREDIT_NOTE`: Generated automatically when a refund is `PROCESSED`, or manually by Admin (`POST /api/v1/admin/invoices/{id}/credit-notes`).

## Concurrency-Safe Sequence Allocation
`invoice_number_sequences` uses pessimistic row locking (`PESSIMISTIC_WRITE`) per `(document_type, financial_year)` to prevent gaps or duplicate numbers under parallel checkout traffic.

## Branded A4 PDF Generation & Email Delivery
- Uses **Apache PDFBox 3.0.8** (`InvoicePdfService`) to render clean multi-page green-and-white (`#166534` / `#F0FDF4`) A4 wholesale invoices directly from immutable DB snapshots.
- Customers and authorized Admins download PDFs securely via `GET /api/v1/invoices/{id}/download` and email PDF attachments via `POST /api/v1/invoices/{id}/email`.
