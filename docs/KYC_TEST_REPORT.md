# Delivery Partner KYC & Profile Photo Test Report

## Backend Verification (`./mvnw.cmd clean verify`)
- **Compiled**: `685` main Java files + `18` test files (`Java 21`, Spring Boot `4.0.0`) cleanly (`BUILD SUCCESS`).
- **Surefire JUnit Suite**: **56 tests run, 0 failures, 0 errors, 0 skipped**.
- **Failsafe IT (`FreshBulkMySqlMigrationIT`)**: `Tests run: 1, Skipped: 1` (skipped as expected when `RUN_MYSQL_IT` environment variable is unset).
- **New Integration Suite Covered (`DeliveryPartnerKycAndPhotoTest`)**:
  - Profile photo upload (`512x512` normalization), authenticated stream with `X-Content-Type-Options: nosniff`, JPEG metadata stripping replacement, `<svg onload=...>` rejection, and photo removal clearing `users.profileImageUrl`.
  - Privacy-by-design Aadhaar handling: rejects full 12-digit Aadhaar strings (`400`), formats last 4 digits strictly as `XXXX XXXX 4321`, confirms `encryptedDocumentNumber` remains `null`, and verifies private document bytes on disk inside `storage/private/kyc/` are AES-256-GCM encrypted.
  - Lowercase PAN normalization -> uppercase, regex syntax rejection on malformed PANs, masked response (`AB***1234F`), AES-256-GCM encryption at rest, and malicious HTML/script PDF rejection.
  - Full RBAC & workflow verification: denies Customer access (`403`), enforces cross-partner preview/delete isolation (`403`), enforces `401` on unauthenticated previews, enforces `Cache-Control: no-store` on authorized previews, blocks self-review/self-approval (`403`), requires mandatory rejection reason (`400` on blank), supports document replacement with prior version archival, calculates `VERIFIED` overall KYC without disturbing `emailVerified` or `DeliveryPartnerProfile.verificationStatus`, and validates de-duplicated expiry reminders + grace-period eligibility preservation.

## Frontend Verification (`npm run lint && npx vitest run --run && npm run build`)
- **ESLint (`eslint .`)**: Exited `0` (0 errors, 0 warnings).
- **Vitest Suite (`Phase11KycAndProfilePhoto.test.jsx` + 10 existing suites)**: **11 test files passed (11), 58 tests passed (58)**.
- **Production Bundle (`vite build`)**: Transformed `2,468` modules with split lazy route chunks (`DeliveryPartnerKycManagement`, `DeliveryPartnerKycReview`) in `11.35s`.
