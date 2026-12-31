# Phase 9 Analytics Definitions & Financial Integrity Rules

## 1. Quantity & Unit Normalization
All cross-product vegetable volume sums convert order, batch, purchase, and wastage quantities to **kilograms (KG)** via `UnitNormalizationUtil.toKilograms(quantity, unit, product)`:
- `GRAM` -> `qty * 0.001`
- `TONNE` -> `qty * 1000.000`
- `CRATE` / `BAG` / `BOX` / `PIECE` / `BUNCH` -> `qty * product.unitConversionFactor`

## 2. Prior-Period Comparisons
`ExecutiveDashboardService.buildGrowth(...)` guards against zero denominators (`noPriorBaseline: true` when `previousValue == 0`) so percentages never throw `ArithmeticException` or render `Infinity`/`NaN`.

## 3. Financial Separation Principles
- **Revenue vs Cash Flow**: P&L revenue recognizes delivered/active wholesale orders excluding GST; Gateway Collections report Razorpay/COD/Credit cash receipts separately and compute `cashInflowVsProfitGap`.
- **GST Separation**: `gstCollected` is always reported separately from `netRevenue`, accompanied by the mandatory disclaimer: *"Informational internal analytics summary — not an audited statutory GSTR filing."*

## 4. RFM & Supplier Scorecards
- **Customer RFM**: Advisory segmentation only — RFM scores **never** automatically reduce or suspend customer credit limits.
- **Weighted Supplier Scorecard**: `Quality (35%) + Delivery SLA (30%) + Price Competitiveness (20%) + Fulfillment (15%)`. Accounts with `< app.analytics.min-supplier-observations` GRNs are flagged `INSUFFICIENT_OBSERVATIONS`.
