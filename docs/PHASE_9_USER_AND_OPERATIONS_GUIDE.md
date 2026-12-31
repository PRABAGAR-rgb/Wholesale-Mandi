# Phase 9 Forecasting Engine, Smart Intelligence, Assistant & Report Center Guide

## 1. Statistical Demand & Price Forecasting
- **5 Competing Models**: `MOVING_AVERAGE_7D`, `WEIGHTED_MOVING_AVERAGE`, `EXPONENTIAL_SMOOTHING`, `SEASONAL_NAIVE_7D`, `TREND_OLS_REGRESSION` (Apache Commons Math `SimpleRegression`).
- **Chronological Backtesting**: `ForecastEvaluationService` evaluates every candidate model using strict rolling-origin walk-forward prefixes (zero future leakage) measuring `MAE`, `RMSE`, `WAPE %`, and `Bias` against a naive previous-day baseline.
- **Insufficient Data Handling**: Active SKUs with `< app.analytics.forecast-min-history-days` non-zero sales days receive `ForecastDataQuality.INSUFFICIENT_DATA` (`"Insufficient historical data for a reliable forecast."`) instead of fabricated projections.
- **Advisory Price Guard**: `PriceForecastService` computes selling & purchase cost trends + standard deviation volatility purely as advisory analytics; it **never** modifies `products.base_price`.

## 2. Smart Replenishment & Expiry Risk
- `SmartReplenishmentService` computes safety stock, reorder point (ROP), incoming approved/open PO stock, and expiring batches.
- **Zero Auto-PO Rule**: Suggestions start as `PENDING_REVIEW`. Only an authorized Admin/Super Admin explicitly approving a recommendation can convert it into a **DRAFT** `PurchaseOrder` via `PurchaseService.createPurchaseOrder(..., submitImmediately = false)`.
- `InventoryRiskService` flags expiring batches (`CRITICAL` / `HIGH` / `MEDIUM` / `LOW`) based on forecasted daily sell-through vs remaining days to expiry.
- `SmartAlertService` runs deduplicated anomaly checks using `dedup_key` and configurable cooldown windows (`app.analytics.alert-cooldown-hours`).

## 3. Read-Only Business Assistant
- `BusinessAssistantService` maps natural-language business questions to allowlisted BI domains via `IntentRecognitionService`, enforces caller RBAC permissions per domain, and rejects SQL keywords or mutation prompts (`BLOCKED_UNSAFE_INPUT`).

## 4. BI Report Center & Scheduled Email Delivery
- Supports **17 wholesale BI reports** across `CSV` (`CsvSanitizer`), `EXCEL` (Apache POI styled `XSSFWorkbook` with formula protection), and `PDF` (Apache PDFBox A4 branded reports).
- `EXPORT_FINANCIAL_REPORTS` permission is strictly required to export `PROFIT_AND_LOSS_STATEMENT` and `GST_TAX_SUMMARY_REPORT`.
- `ReportScheduler` dispatches attachments over centralized Gmail SMTP (`EmailService`) **only** to active, email-verified `ADMIN` / `SUPER_ADMIN` accounts (`skippedUnverifiedCount` is logged for any unauthorized/unverified address).
