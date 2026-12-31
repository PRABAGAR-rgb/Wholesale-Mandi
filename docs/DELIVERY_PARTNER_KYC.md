# Delivery Partner KYC & Identity Document Management (`Arun Wholesale Mandi`)

## Overview
Extends `/profile` for authenticated users carrying the `DELIVERY_PARTNER` role (without replacing Phase 1–10 features) and introduces an administrative KYC verification workspace (`Delivery Partner KYC`).

## Database Changes (`V23__delivery_partner_kyc_and_profile_photos.sql`)
- `delivery_partner_profiles`: added optional RC metadata columns `vehicle_owner_name`, `vehicle_manufacturer`, `vehicle_model`, `vehicle_registration_date` while preserving existing records and approval status.
- `user_profile_photos`: stores ordinary circular avatar storage key, dimensions, SHA-256 checksum, and MIME type cleanly outside the `users` table (no Base64 blobs in DB).
- `delivery_partner_kyc`: overall KYC lifecycle state (`overall_status`, submission/verification timestamps, `verified_by`, `grace_period_ends_at`), kept strictly separate from `email_verified`, `account_status`, and `delivery_partner_profiles.verification_status`.
- `delivery_partner_documents`: stores versioned private document records referencing AES-256-GCM encrypted files under `storage/private/kyc/`, plus masked numbers (`masked_document_number`) and optional encrypted sensitive values (`PAN`, `Driving Licence`, `Policy Number`). Full 12-digit Aadhaar numbers are **never** stored.
- `document_verification_history`: immutable chronological audit log of uploads, submissions, approvals, rejections, replacements, and expiry transitions.
- `driving_licence_details` & `vehicle_insurance_details`: structured licence and policy metadata with configurable expiry warnings (`30`, `15`, `7`, `EXPIRED`).
- `kyc_policy_settings` & `kyc_reminder_logs`: Super Admin policy configuration and de-duplicated expiry notification log.

## Required Environment Variables
```env
KYC_STORAGE_DIR=./storage
KYC_MAX_PHOTO_BYTES=5242880
KYC_MAX_DOCUMENT_BYTES=10485760
KYC_ENCRYPTION_KEY=
KYC_REQUIRE_FOR_NEW_ASSIGNMENT=true
KYC_EXISTING_PARTNER_GRACE_DAYS=30
KYC_RETENTION_SUPERSEDED_DAYS=90
KYC_RETENTION_REJECTED_DAYS=180
KYC_EXPIRY_CHECK_CRON="0 30 1 * * *"
```

## Required Manual Pre-Launch Approvals
1. Confirm lawful business basis and privacy policy wording for Aadhaar masking vs alternative government IDs under applicable local regulations.
2. Confirm whether `require_pan` should remain optional or be enabled for TDS/payout reporting.
3. Set a dedicated >= 32-byte `KYC_ENCRYPTION_KEY` in staging/production `.env` or secret manager before deployment.
