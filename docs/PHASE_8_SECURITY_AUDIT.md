# Phase 8 Security Audit & RBAC Controls

## 17 New Phase 8 Permissions (`V20` + `PermissionService`)
- **Admin / Super Admin**: `VIEW_PAYMENTS`, `VERIFY_PAYMENTS`, `RECONCILE_PAYMENTS`, `PROCESS_REFUNDS`, `MANAGE_INVOICES`, `MANAGE_TAX_SETTINGS`, `MANAGE_DELIVERIES`, `MANAGE_DELIVERY_PARTNERS`, `ASSIGN_DELIVERY_PARTNER`, `OVERRIDE_DELIVERY_OTP`, `MANAGE_COD_SETTLEMENTS`, `VIEW_DELIVERY_REPORTS`.
- **Customer**: `INITIATE_ONLINE_PAYMENT`, `VIEW_OWN_PAYMENTS`, `VIEW_OWN_INVOICES`, `DOWNLOAD_INVOICES`, `REQUEST_REFUND`, `TRACK_OWN_ORDER`.
- **Delivery Partner (`ROLE_DELIVERY_APPROVED`)**: `UPDATE_ASSIGNED_DELIVERY`, `SUBMIT_DELIVERY_LOCATION`, `VERIFY_DELIVERY_OTP`, `RECORD_COD_COLLECTION`.

## Security Highlights
- Strict ownership checks on every customer payment, invoice PDF download, refund request, order tracking, and OTP generation endpoint.
- Delivery partners are blocked at both `SecurityConfig` URL level and `@PreAuthorize` method level from `/api/v1/orders/**` customer OTP endpoints.
- Webhook signature verified cleanly before JSON mutation, with PII redaction on audit logs.
