# Inventory Costing & Historical COGS (`InventoryCostRecord`)

- **Service**: `InventoryCostService`.
- **Batch Landed Cost**: Each accepted GRN batch records `landedUnitCost = (acceptedBaseValue + proportionalProcurementCharges) / acceptedQuantity` on `InventoryBatch` (`BATCH_RECEIPT` cost record).
- **COGS Consumption**:
  - When an order transitions to `OrderStatus.DELIVERED`, `OrderService` consumes FEFO batch allocations via `InventoryCostService.recordSaleCogs` using each fulfilled batch's true historical landed unit cost (`COGS_SALE`), persisting `cogsAmount` on `Order`.
  - When inspected customer return items are marked `SELLABLE`, `ReturnService` creates a restored batch at historical unit cost and posts a negative `CUSTOMER_RETURN_RESTORE` record so COGS reflects net retained sales (`recognizedSales - customerReturnCredits` vs net `COGS`).
- **Stock Valuation (`GET /api/v1/admin/business-reports/stock-valuation`)**: Computes available + reserved physical stock valuation using weighted `landedUnitCost`.
