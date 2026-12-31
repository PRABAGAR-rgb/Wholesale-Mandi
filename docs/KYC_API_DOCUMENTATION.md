# KYC & Profile Photo REST API Documentation

All endpoints require valid Bearer JWT authentication and independent tab-session binding. Private document previews emit strict `Cache-Control: no-store, must-revalidate`, `Pragma: no-cache`, and `X-Content-Type-Options: nosniff` headers.

## Profile Photo APIs (`ProfilePhotoController`)
- `GET /api/v1/profile/photo` — Get current user's photo metadata (`hasPhoto`, `photoUrl`, dimensions).
- `GET /api/v1/profile/photo/content` — Stream own sanitized profile photo image.
- `GET /api/v1/profile/photo/users/{userId}/content` — Stream photo (owner or authorized Admin/Super Admin).
- `POST /api/v1/profile/photo` — Multipart upload/replace (`file`, max `5 MB`).
- `DELETE /api/v1/profile/photo` — Remove profile photo and restore initials fallback.

## Delivery Partner KYC APIs (`DeliveryPartnerKycController`)
*(Requires `ROLE_DELIVERY_PARTNER` + `PERM_VIEW_OWN_KYC` / `PERM_MANAGE_OWN_KYC`)*
- `GET /api/v1/delivery-partner/kyc` — Complete KYC summary, progress, masked metadata, history, and eligibility.
- `GET /api/v1/delivery-partner/kyc/documents` — List active own KYC documents.
- `POST /api/v1/delivery-partner/kyc/documents` — Upload confidential document (max `10 MB`, `JPG`/`JPEG`/`PNG`/`WEBP`/`PDF`).
- `PUT /api/v1/delivery-partner/kyc/documents/{id}` — Replace document cleanly while archiving prior version.
- `GET /api/v1/delivery-partner/kyc/documents/{id}/preview` — Authenticated owner-only decrypted preview.
- `DELETE /api/v1/delivery-partner/kyc/documents/{id}` — Delete draft, rejected, or replacement-required document.
- `POST /api/v1/delivery-partner/kyc/submit` — Submit draft documents for review.
- `GET /api/v1/delivery-partner/kyc/history` — Chronological verification history.
- `PUT /api/v1/delivery-partner/kyc/driving-licence` — Save/update driving licence metadata.
- `PUT /api/v1/delivery-partner/kyc/vehicle-insurance` — Save/update vehicle insurance metadata.
- `PUT /api/v1/delivery-partner/kyc/vehicle-profile` — Update vehicle RC metadata preserving approval status.

## Admin & Super Admin KYC APIs (`AdminKycController`)
- `GET /api/v1/admin/delivery-partners/kyc/stats` — Summary counts across all 7 KPI cards (`PERM_VIEW_KYC_DOCUMENTS`).
- `GET /api/v1/admin/delivery-partners/kyc` — Searchable/filterable roster (`PERM_VIEW_KYC_DOCUMENTS`).
- `GET /api/v1/admin/delivery-partners/{id}/kyc` — Detailed masked KYC dossier (`PERM_VIEW_KYC_DOCUMENTS`).
- `GET /api/v1/admin/kyc/documents/{id}/preview` — Authenticated reviewer preview (`PERM_VIEW_KYC_DOCUMENTS`).
- `POST /api/v1/admin/kyc/documents/{id}/approve` — Approve document (`PERM_APPROVE_KYC_DOCUMENTS`).
- `POST /api/v1/admin/kyc/documents/{id}/reject` — Reject document with mandatory reason (`PERM_REJECT_KYC_DOCUMENTS`).
- `POST /api/v1/admin/kyc/documents/{id}/request-replacement` — Request replacement (`PERM_REJECT_KYC_DOCUMENTS`).
- `GET /api/v1/admin/delivery-partners/{id}/kyc/history` — Partner verification history (`PERM_VIEW_KYC_DOCUMENTS`).
- `GET /api/v1/admin/kyc/expiring-documents` — List expiring/expired documents (`PERM_VIEW_KYC_DOCUMENTS`).
- `GET/PUT /api/v1/admin/kyc/policy` — View/update KYC requirements & retention policy (`PERM_MANAGE_KYC_POLICIES`).
- `GET /api/v1/admin/kyc/audit-logs` — Sanitized KYC & photo audit logs (`PERM_VIEW_KYC_AUDIT_LOGS`).
- `POST /api/v1/admin/kyc/run-expiry-check` — Trigger immediate expiry & retention sweep (`PERM_REVIEW_KYC_DOCUMENTS`).
