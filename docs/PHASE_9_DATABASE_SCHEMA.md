# Phase 9 Database Schema (`V21__phase9_analytics_forecasting_bi.sql`)

All 21 Phase 9 tables use `BIGINT AUTO_INCREMENT` primary keys, `DECIMAL` monetary/quantity precision (never `FLOAT`/`DOUBLE`), UTC timestamps (`TIMESTAMP(6)`), and globally unique constraint prefixes (`pk_p9_*`, `uk_p9_*`, `fk_p9_*`, `idx_p9_*`).

## Tables Added in `V21`
1. `analytics_daily_sales` — Daily order volume, gross/net sales, GST, AOV, KG volume, payment mix.
2. `analytics_daily_inventory` — Daily SKU counts, low/out-of-stock SKUs, valuation, wastage, turnover.
3. `analytics_daily_financials` — Net revenue, COGS, gross/net profit, expenses, GST, collections, receivables/payables.
4. `analytics_customer_metrics` — Per-customer order counts, spend, credit limit/used/overdue snapshots.
5. `analytics_supplier_metrics` — Per-supplier PO, GRN accepted/rejected KG, wastage cost, lead-time snapshots.
6. `analytics_delivery_metrics` — Delivery completion, on-time SLA, OTP/POD verification, COD settlement metrics.
7. `forecast_model_runs` — Audit run metadata for demand and price forecasting jobs.
8. `demand_forecasts` — Predicted KG demand, 80% bounds, historical days, `data_quality`, and diagnostic messages.
9. `price_forecasts` — Advisory purchase cost & selling margin outlook with volatility (never mutates live catalog prices).
10. `forecast_evaluations` — Rolling-origin chronological `MAE`, `RMSE`, `WAPE %`, `Bias`, and naive baseline benchmarks.
11. `replenishment_recommendations` — Reorder point, safety stock, urgency, approval status, `draft_purchase_order_id`.
12. `inventory_risk_records` — Per-batch expiry countdown, expected sell-through, at-risk KG/value, recommended actions.
13. `customer_segments` — Persisted RFM scores (`CHAMPIONS`, `LOYAL_BULK_BUYERS`, `HIGH_GROWTH_BUYERS`, `NEW_CUSTOMERS`, `AT_RISK_CUSTOMERS`, `DORMANT_CUSTOMERS`).
14. `supplier_performance_scores` — Weighted scorecards (35% quality, 30% delivery, 20% price, 15% fulfillment) + observation counts.
15. `business_anomalies` — Detected operational spikes/drops with expected vs observed deviation %.
16. `smart_alerts` — Deduplicated alert lifecycle (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`, `DISMISSED`) with cooldown window.
17. `report_templates` — Catalog of 17 BI, inventory, operational, and financial report definitions with required permissions.
18. `report_schedules` — Daily/weekly/monthly automated email delivery configurations.
19. `report_generation_jobs` — Generated file job tracking (`PROCESSING`, `COMPLETED`, `FAILED`), filename, size, row count.
20. `report_execution_history` — Idempotent email delivery logs tracking verified sent vs skipped unverified recipients.
21. `analytics_job_history` — Scheduled BI aggregation job logs and run-key locking.
