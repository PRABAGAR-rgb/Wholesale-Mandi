# Profile Photo Management Guide

## Architecture
- **Frontend**: `ProfilePhotoUpload.jsx`, `ProfilePhotoCropModal.jsx` (powered by `react-easy-crop`), and `ProfileAvatar.jsx`.
- **Supported Formats**: JPG, JPEG, PNG, WEBP up to `5 MB`.
- **Cropping & Normalization**: Interactive circular cropper supports pan, zoom in/out (`1x`–`3x`), `-90°` / `+90°` rotation, live circular preview, and HTML5 canvas export scaled to `512 × 512 px`.
- **Backend Processing (`ProfilePhotoService` + `DocumentStorageService`)**:
  - Validates declared MIME type, file magic bytes, and rejects `<svg`, `<html`, `<script`, and `MZ` payloads.
  - Re-encodes JPEG/PNG via `ImageIO` to strip EXIF/GPS/camera metadata cleanly and persists to isolated `storage/profile-photos/{uuid}.{ext}`.
  - Stores only the pointer URL (`/api/v1/profile/photo/users/{userId}/content?v={epoch}`) and `user_profile_photos` metadata row cleanly across logouts, refreshes, and backend restarts.
- **UI Propagation**: Shown cleanly in Navbar, Account Dropdown, `CustomerDashboard`, `DeliveryDashboard`, `ManageUsers`, `CustomerManagement`, `DeliveryApprovals`, `DeliveryFleetManagement`, and `DeliveryPartnerKycManagement`.
- **Customer Scope**: Customer profile photos are completely optional; customers are never prompted for Aadhaar, PAN, or driving licences.
