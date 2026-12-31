# Wholesale Pricing & Bulk Tier Engine

## 1. Daily Market Price Updates
Implemented in [PricingManagementService.java](file:///D:/Whole%20Sale%20Vegetables/Arun Wholesale Mandi/backend/src/main/java/com/freshbulk/service/PricingManagementService.java) and [PriceHistory.java](file:///D:/Whole Sale Vegetables/Arun Wholesale Mandi/backend/src/main/java/com/freshbulk/entity/PriceHistory.java):
- All internal updates are labeled `Arun Wholesale Mandi price`.
- Updates preserve immutable `price_history` rows (`oldPrice`, `newPrice`, `priceDifference`, `marketReferencePrice`, `effectiveAt`, `changedBy`, `reason`) and automatically reflect in the public customer catalogue.
- Supports both single-product updates and transactional bulk daily updates (`POST /api/v1/admin/prices/bulk`).

## 2. Bulk Quantity Tiers & Authoritative Preview
- **Pricing Model:** All-units tier pricing using `BigDecimal` scaled with `RoundingMode.HALF_UP` to `2` decimal places for money and `3` decimal places for quantities.
- **Overlap Guard:** `PricingManagementService.validateNoOverlappingTiers` rejects overlapping quantity ranges and invalid `minimumQuantity > maximumQuantity` bounds.
- **Backend Price Preview (`POST /api/v1/products/{id}/price-preview`):** Validates `ACTIVE` product status, `APPROVED` supplier, matching selling unit, `minimumOrderQuantity`, `quantityIncrement`, and live sellable stock before returning `appliedUnitPrice`, `totalPrice`, and `savings` without modifying inventory or creating an order.
