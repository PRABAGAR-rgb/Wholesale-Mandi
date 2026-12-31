# Phase 8 Automated Testing Guide

## Backend Integration Tests (`Phase8PaymentsInvoicesDeliveryTest.java`)
- Executes full Spring Boot Web + Spring Security + H2 MySQL-mode + GreenMail SMTP + `@MockitoBean RazorpayGatewayService` integration scenarios:
  - Razorpay order creation (`amountInPaise`), signature tamper failure (`400`), valid verification (`CAPTURED`), Apache PDFBox A4 binary verification (`%PDF-`), and cross-customer download isolation (`403`).
  - Webhook invalid signature rejection (`401`), `payment.captured` idempotent replay protection (`DUPLICATE`), and manual reconciliation (`MATCHED`).
  - Super Admin GST registration GSTIN validation, inter-state `IGST` mixed `INVOICE_CUM_BILL_OF_SUPPLY` generation, refund cap enforcement, approval, processing, and automatic `CreditNote` creation.
  - Dynamic delivery charge calculation (`base + weight + distance`), partner dispatch assignment, GPS coordinate upload, delivery OTP partner isolation (`403`), COD prerequisite enforcement, duplicate COD block (`409`), OTP completion (`DELIVERED`), and idempotent COD batch settlement.

## Frontend Vitest Suite (`Phase8PaymentsInvoicesDelivery.test.jsx`)
- Verifies Customer `OrderTracking` (Leaflet map + OTP reveal), `MyInvoices`, Delivery Partner `DeliveryDetails` COD submission, Admin `GstSettings`, and RBAC protection (`Access Denied` for customers visiting Admin routes).
