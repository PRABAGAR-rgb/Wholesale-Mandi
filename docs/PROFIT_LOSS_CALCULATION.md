# Management Profit & Loss Accounting (`ProfitCalculationService`)

- **Revenue Recognition**: Sales are recognized when wholesale orders reach `OrderStatus.DELIVERED`, deducting `salesDiscounts` and approved `customerReturnCredits` to derive **Net Sales**.
- **Gross Profit**: `Net Sales - Cost of Goods Sold (net COGS from historical landed batch costs, adjusted for sellable return restorations)`.
- **Operating Profit**: `Gross Profit - Approved Operating Expenses - Recognized Approved Wastage Loss`.
- **Double-Counting Guards**:
  - Freight capitalized into PO/GRN `landedUnitCost` flows through COGS upon sale rather than being subtracted again as a duplicate operating expense.
  - Only `APPROVED` expenses (`approvalStatus = 'APPROVED'`) and `APPROVED` wastage losses (`approvalStatus = 'APPROVED'`) are deducted.
  - Expired/spoiled stock already processed via expiry sweep cannot be double-counted as manual wastage.
