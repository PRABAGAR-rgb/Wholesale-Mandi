# Phase 8 Frontend UI Guide

## Customer Pages
- `CheckoutPage.jsx`: Added `RAZORPAY_ONLINE` checkout option alongside COD and Credit Terms, launching Razorpay Checkout cleanly with signature verification and retry fallback.
- `PaymentSuccess.jsx` (`/payment/success/:orderId`) & `PaymentFailed.jsx` (`/payment/failed/:orderId`): Instant receipt/invoice actions & one-click retry.
- `MyPaymentHistory.jsx` (`/customer/payments`): Gateway/Razorpay tab + offline/credit ledger tab.
- `MyInvoices.jsx` (`/customer/invoices`) & `InvoiceDetails.jsx` (`/customer/invoices/:id`): View invoices & credit notes, download PDFs, and trigger email attachments.
- `OrderTracking.jsx` (`/orders/:orderNumber/track`): Real-time status timeline, React-Leaflet OpenStreetMap coordinates marker, and **Customer-Only Delivery Confirmation OTP**.
- `RefundStatus.jsx` (`/customer/refunds`): Submit partial/full refunds on paid orders and track status.

## Delivery Partner Pages
- `DeliveryDashboard.jsx`, `MyAssignments.jsx` (`/delivery/assignments`), `DeliveryDetails.jsx` (`/delivery/assignments/:id`), `DeliveryHistory.jsx`, `MyCodCollections.jsx`.
- Includes availability toggle, status workflow buttons, browser Geolocation opt-in, COD collection submission, and 6-digit OTP verification.

## Admin & Super Admin Pages
- `GatewayPaymentsManagement.jsx`, `PaymentReconciliation.jsx`, `RefundManagement.jsx`, `InvoiceManagement.jsx`, `GstSettings.jsx`, `DeliveryManagement.jsx`, `DeliveryFleetManagement.jsx`, `CodSettlementManagement.jsx`.
