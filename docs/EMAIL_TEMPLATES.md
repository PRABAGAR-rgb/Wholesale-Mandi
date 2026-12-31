# FreshBulk HTML Email Templates

All Thymeleaf templates reside under [templates/email/](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/resources/templates/email) and extend [base-layout.html](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/resources/templates/email/base-layout.html) using inline email-compatible CSS, Arun Wholesale Mandi palette (`#166534`, `#14532D`, `#F0FDF4`, `#FFFFFF`, `#1F2937`, `#6B7280`), escaped `th:text` bindings, max 600px width, and auto-generated plain-text MIME alternatives.

## Active Templates

| Template File | EmailType | Trigger |
|---|---|---|
| `base-layout.html` | Layout | Shared branded wrapper |
| `email-verification.html` | `EMAIL_VERIFICATION` | Customer/Supplier/Delivery registration & OTP resend |
| `welcome.html` | `WELCOME` | Completed email verification |
| `password-reset.html` | `PASSWORD_RESET` | Forgot password 6-digit OTP request |
| `password-changed.html` | `PASSWORD_CHANGED` | Password reset or account password change |
| `login-alert.html` | `LOGIN_ALERT` | New authentication session (when user preference enabled) |
| `supplier-registration.html` | `SUPPLIER_REGISTRATION` | New supplier application notice to active Admins/Super Admins |
| `supplier-approved.html` | `SUPPLIER_APPROVED` | Admin/Super Admin approves supplier |
| `supplier-rejected.html` | `SUPPLIER_REJECTED` | Admin/Super Admin rejects supplier |
| `delivery-partner-approved.html` | `DELIVERY_PARTNER_APPROVED` | Admin/Super Admin approves delivery partner |
| `delivery-partner-rejected.html` | `DELIVERY_PARTNER_REJECTED` | Admin/Super Admin rejects delivery partner |
| `admin-invitation.html` | `ADMIN_INVITATION` | Super Admin invites new Administrator |
| `account-suspended.html` | `ACCOUNT_SUSPENDED` | Admin/Super Admin suspends/blocks user |
| `account-status-update.html` | `ACCOUNT_REACTIVATED` | Admin/Super Admin reactivates user |

## Inactive Future-Phase Templates (Reserved for Phase 5+)

Prepared for [CommerceEmailEventPublisher.java](file:///d:/Whole%20Sale%20Vegetables/Arun%20Wholesale%20Mandi/backend/src/main/java/com/freshbulk/event/email/CommerceEmailEventPublisher.java); not triggered until order, payment, invoice, or delivery workflows exist:

- `order-confirmation.html` (`ORDER_CONFIRMATION`)
- `order-status-update.html` (`ORDER_STATUS_UPDATE`)
- `payment-confirmation.html` (`PAYMENT_CONFIRMATION`)
- `invoice.html` (`INVOICE` with PDF attachment helper ready in `EmailService.sendEmailWithAttachment`)
- `delivery-confirmation.html` (`DELIVERY_CONFIRMATION`)
