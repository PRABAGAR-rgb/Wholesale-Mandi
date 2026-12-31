# KYC Verification & Expiry Workflow

## End-to-End Lifecycle
1. Delivery partner opens `/profile` and uploads required/optional documents cleanly into AES-256-GCM encrypted private storage as `DRAFT`.
2. Delivery partner inspects previews via authenticated no-cache session viewer (`DocumentPreviewModal`) and submits via **Submit Documents for Review** (`PENDING_VERIFICATION`).
3. Authorized Admins (`VIEW_KYC_DOCUMENTS`, `REVIEW_KYC_DOCUMENTS`, `APPROVE_KYC_DOCUMENTS`, `REJECT_KYC_DOCUMENTS`) open **Delivery Partner KYC** from the admin navigation.
4. Reviewers inspect masked identifiers, document previews, expiry warnings, and verification history, and either:
   - **Approve** individual documents (with confirmation dialog),
   - **Reject** (mandatory reason), or
   - **Request Replacement** (`REPLACEMENT_REQUIRED` with mandatory reason).
   - **Self-Approval Prevention**: Backend throws `403 Forbidden` if a reviewer attempts to approve/reject their own submitted KYC documents.
5. `DeliveryPartnerKyc.overallStatus` transitions to `VERIFIED` automatically only when all configured required documents are `APPROVED` and unexpired.
6. Manual visual review strictly checks document legibility and metadata consistency; it never claims official UIDAI, NSDL/Income Tax, or RTO/Parivahan API authentication.

## Document Expiry & Grace Period Policy
- `DocumentExpiryService` checks approved documents daily (`Asia/Kolkata`) against `30`, `15`, and `7`-day warning tiers and marks expired documents as `EXPIRED`, sending de-duplicated emails & in-app notifications via `kyc_reminder_logs`.
- Existing `APPROVED` delivery partners retain assignment eligibility during `existingPartnerGracePeriodDays` unless a required driving licence or insurance document is `EXPIRED`.
