# KYC Security, Storage & Privacy Architecture

## Data Minimization & Masking
- **Aadhaar**: Full 12-digit Aadhaar numbers, biometrics, and Aadhaar OTPs are explicitly rejected and never persisted. Only the last 4 digits are collected (optional alternative govt ID is also supported) and formatted as `XXXX XXXX 1234`.
- **PAN**: Lowercase normalized to uppercase, validated syntactically (`^[A-Z]{5}[0-9]{4}[A-Z]$`), masked in DTO responses (`AB***1234F`), and encrypted at rest via `AES/GCM/NoPadding`.
- **Driving Licence & Insurance Policy Numbers**: Masked (`****1234`) in API responses and encrypted at rest with AES-256-GCM.

## Isolated Encrypted Storage
- `storage/profile-photos/`: ordinary circular user avatars sanitized via `ImageIO` re-encoding (EXIF/GPS stripped) with random UUID filenames. Excluded from Git via `.gitignore`.
- `storage/private/kyc/{identity,pan,driving-licence,vehicle-rc,insurance,other}/`: confidential KYC uploads are encrypted at rest as AES-256-GCM `.enc` blobs using random UUID keys (`storage/` is completely isolated from static resource handlers and Nginx public routes).

## Upload & Transport Hardening
- Magic-byte header checks for JPEG (`FF D8 FF`), PNG (`89 50 4E 47`), WEBP (`RIFF...WEBP`), and PDF (`%PDF-`).
- Rejects `<svg`, `<html`, `<script`, and `MZ` executable payloads; parses PDFs safely via Apache PDFBox (`Loader.loadPDF`).
- Private preview endpoints send `Cache-Control: no-store, must-revalidate`, `Pragma: no-cache`, and `X-Content-Type-Options: nosniff`; service worker `sw.js` explicitly skips `/api/` and `/actuator/`.

## Audit & Retention
- Every photo upload/replace/delete and KYC document upload/view/replace/submit/approve/reject/expiry/policy action is recorded in `erp_audit_logs` & `document_verification_history` without logging document contents, full numbers, or keys.
- Superseded and rejected versions receive configurable `retention_expires_at` windows purged cleanly by `DocumentExpiryService`.
