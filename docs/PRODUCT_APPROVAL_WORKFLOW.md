# Product Approval Workflow

Implemented in [ProductManagementService.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/service/ProductManagementService.java) and [ProductApproval.java](file:///D:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/entity/ProductApproval.java):

1. **Draft (`DRAFT`):** Supplier creates a vegetable listing (with SKU `AWM-...`, MOQ, pricing tiers, optional opening stock, and validated images) hidden from customers.
2. **Submit (`PENDING_APPROVAL`):** Supplier calls `POST /api/v1/supplier/products/{id}/submit`. Active Admins and Super Admins receive in-app notifications and outbox emails via `product-submitted.html`.
3. **Review Decision:**
   - **Approve:** Admin calls `POST /api/v1/admin/products/{id}/approve`. Suppliers cannot approve their own products (`ForbiddenActionException`). Transitions to `ACTIVE` (or `APPROVED` if `activateOnApproval=false`) and emails the supplier (`product-approved.html`).
   - **Reject:** Admin calls `POST /api/v1/admin/products/{id}/reject` with a mandatory `reason`. Transitions to `REJECTED` and emails the supplier (`product-rejected.html`), allowing revision and resubmission.
4. **Sensitive Reapproval Snapshot:** When a Supplier edits sensitive attributes (`name`, `categoryId`, `baseUnit`, `qualityGrade`, `minimumOrderQuantity`, or `basePrice`) on an already-`ACTIVE` product, proposed changes are queued in `pendingChangesJson` (`hasPendingReapproval=true`) while customers continue viewing the approved listing until an Admin approves the update.
