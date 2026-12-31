# Phase 9: Business Intelligence, Forecasting & Analytics Architecture

## 1. Overview
Phase 9 transforms **Arun Wholesale Mandi (FreshBulk)** into a data-driven B2B wholesale vegetable BI platform without impacting transactional checkout, reservation, or ledger pipelines.

## 2. Logical Layers
- **Persistence (`V21__phase9_analytics_forecasting_bi.sql`)**: 21 normalized InnoDB tables (`utf8mb4_unicode_ci`) storing daily sales/inventory/financial snapshots, demand/price forecasts, rolling-origin evaluations, replenishment recommendations, inventory expiry risk, RFM segments, weighted supplier scorecards, anomalies, smart alerts, report templates, schedules, jobs, and execution logs.
- **Analytics Engine (`com.freshbulk.analytics.*`)**: Read-only aggregation services computing live metrics with unit normalization (`UnitNormalizationUtil`), zero-denominator-safe growth comparisons, and period presets (`TODAY`, `YESTERDAY`, `7D`, `MONTH`, `30D`, `FY`, custom dates).
- **Forecasting Engine (`com.freshbulk.forecasting.*`)**: Deterministic statistical forecasting (`MovingAverageModel`, `WeightedMovingAverageModel`, `ExponentialSmoothingModel`, `SeasonalNaiveModel`, `TrendRegressionModel` via Apache Commons Math 3.6.1) + chronological rolling-origin cross-validation (`ForecastEvaluationService`).
- **Smart Intelligence (`com.freshbulk.intelligence.*`)**: `SmartReplenishmentService` (strictly `PENDING_REVIEW` -> Draft PO upon approval), `InventoryRiskService`, `SmartAlertService` (cooldown deduplication), and `ProductRecommendationService`.
- **Business Assistant (`com.freshbulk.assistant.*`)**: Allowlisted read-only intent dispatcher enforcing RBAC per domain and blocking SQL/mutation attempts.
- **Report Center (`com.freshbulk.reporting.*`)**: On-demand & scheduled UTF-8 CSV (`CsvSanitizer`), Apache POI XLSX (`5.4.0`), and Apache PDFBox (`3.0.8`) exporters reusing centralized Gmail SMTP.
