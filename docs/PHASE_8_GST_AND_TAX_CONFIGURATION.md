# Phase 8 Indian GST & Tax Configuration Guide

## Design Principles
- **Unregistered by Default**: `tax_configuration.gst_registered` starts as `false` with no fabricated GSTIN. Fresh bulk vegetables default to GST-`EXEMPT` (`0.00%`).
- **Validated Activation**: Super Admin enabling GST (`PUT /api/v1/super-admin/tax-settings`) must supply a valid 15-character GSTIN (`33AABCU9603R1ZM` format).
- **Per-Product Historical Rates**: `product_tax_rates` tracks `hsn_code`, `tax_classification` (`EXEMPT`, `NIL_RATED`, `TAXABLE`, `NON_GST`), and effective dates without retro-altering past orders or invoices.
- **Intra-State vs Inter-State Supply**:
  - Same state (`TaxConfiguration.stateName` == delivery `placeOfSupply`): splits GST 50/50 into `CGST + SGST` (or `CGST + UTGST` for Union Territories without legislatures).
  - Different state: applies full `IGST`.
  - Supports both tax-exclusive and tax-inclusive catalog pricing (`prices_tax_inclusive`).
- **Order & Invoice Snapshots**: Tax values are persisted onto `order_items` (`hsn_code_snapshot`, `tax_classification_snapshot`, `cgst_amount`, `sgst_amount`, `igst_amount`, `utgst_amount`) and mirrored onto `invoice_items`.
