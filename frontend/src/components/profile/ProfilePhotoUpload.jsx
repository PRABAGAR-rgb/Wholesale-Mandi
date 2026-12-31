import { useRef, useState } from 'react';
import { Camera, CheckCircle2, Trash2, Upload } from 'lucide-react';
import ProfileAvatar from './ProfileAvatar';
import ProfilePhotoCropModal from './ProfilePhotoCropModal';
import ConfirmDialog from '../common/ConfirmDialog';
import { profileService } from '../../services/profileService';
import { useAuth } from '../../hooks/useAuth';

const ALLOWED_TYPES = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];
const MAX_BYTES = 5 * 1024 * 1024;

export default function ProfilePhotoUpload({
  fullName,
  photoUrl,
  accountStatus,
  roles = [],
  onPhotoUpdated,
}) {
  const { updateProfile } = useAuth();
  const fileInputRef = useRef(null);

  const [selectedSrc, setSelectedSrc] = useState(null);
  const [cropModalOpen, setCropModalOpen] = useState(false);
  const [removeConfirmOpen, setRemoveConfirmOpen] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [error, setError] = useState('');
  const [statusMessage, setStatusMessage] = useState('');

  const handleFilePicked = (file) => {
    setError('');
    setStatusMessage('');
    if (!file) return;
    if (!ALLOWED_TYPES.includes(file.type)) {
      setError('Unsupported image format. Choose JPG, JPEG, PNG, or WEBP.');
      return;
    }
    if (file.size > MAX_BYTES) {
      setError('Selected image exceeds the 5 MB maximum upload size.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      setSelectedSrc(reader.result);
      setCropModalOpen(true);
    };
    reader.onerror = () => setError('Unable to read the selected image file.');
    reader.readAsDataURL(file);
  };

  const handleSaveCropped = async (croppedFile) => {
    setUploading(true);
    setUploadProgress(0);
    setError('');
    try {
      const res = await profileService.uploadPhoto(croppedFile, (evt) => {
        if (evt.total) {
          setUploadProgress(Math.round((evt.loaded * 100) / evt.total));
        }
      });
      const nextUrl = res?.data?.photoUrl || null;
      updateProfile({ profileImageUrl: nextUrl });
      onPhotoUpdated?.(nextUrl);
      setCropModalOpen(false);
      setSelectedSrc(null);
      setStatusMessage('Profile photo saved cleanly.');
    } catch (err) {
      setError(err?.message || 'Unable to upload cropped profile photo.');
    } finally {
      setUploading(false);
      setUploadProgress(0);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleRemovePhoto = async () => {
    setUploading(true);
    setError('');
    setStatusMessage('');
    try {
      await profileService.removePhoto();
      updateProfile({ profileImageUrl: null });
      onPhotoUpdated?.(null);
      setRemoveConfirmOpen(false);
      setStatusMessage('Profile photo removed. Initials avatar restored.');
    } catch (err) {
      setError(err?.message || 'Unable to remove profile photo.');
    } finally {
      setUploading(false);
    }
  };

  return (
    <div className="rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm">
      <p className="mb-3 text-xs font-bold uppercase tracking-wide text-primary">Profile Photo</p>
      <div className="flex flex-col gap-5 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-4">
          <div className="relative">
            <ProfileAvatar src={photoUrl} fullName={fullName} size="xl" />
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              aria-label="Upload or edit profile photo"
              className="absolute bottom-0 right-0 flex h-8 w-8 items-center justify-center rounded-full border-2 border-white bg-primary text-white shadow-sm transition hover:bg-primary-dark cursor-pointer"
            >
              <Camera className="h-4 w-4" aria-hidden="true" />
            </button>
          </div>

          <div>
            <h2 className="font-display text-lg font-bold text-dark">{fullName}</h2>
            <p className="mt-0.5 text-xs text-muted">
              Roles: <span className="font-semibold text-dark">{roles.join(', ')}</span> · Status:{' '}
              <span className="font-semibold text-primary">{accountStatus}</span>
            </p>
            <p className="mt-1 text-xs text-muted">
              Supports JPG, JPEG, PNG, WEBP up to 5 MB · Automatically resized to 512 × 512 px with metadata stripped.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <input
            ref={fileInputRef}
            type="file"
            accept="image/jpeg,image/jpg,image/png,image/webp"
            onChange={(e) => handleFilePicked(e.target.files?.[0])}
            className="hidden"
            aria-label="Choose profile photo file"
          />
          <button
            type="button"
            disabled={uploading}
            onClick={() => fileInputRef.current?.click()}
            className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-primary-dark disabled:opacity-50 cursor-pointer"
          >
            <Upload className="h-4 w-4" aria-hidden="true" />
            {photoUrl ? 'Replace Photo' : 'Upload Photo'}
          </button>

          {photoUrl && (
            <button
              type="button"
              disabled={uploading}
              onClick={() => setRemoveConfirmOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2 text-xs font-semibold text-danger transition hover:bg-red-100 disabled:opacity-50 cursor-pointer"
            >
              <Trash2 className="h-4 w-4" aria-hidden="true" />
              Remove Photo
            </button>
          )}
        </div>
      </div>

      {uploading && (
        <div className="mt-4">
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-gray-100">
            <div
              className="h-full bg-primary transition-all duration-200"
              style={{ width: `${Math.max(15, uploadProgress)}%` }}
            />
          </div>
          <p className="mt-1 text-xs text-muted">Uploading &amp; sanitizing profile photo... {uploadProgress}%</p>
        </div>
      )}

      {error && (
        <p role="alert" className="mt-3 rounded-xl bg-red-50 px-3.5 py-2 text-xs font-medium text-danger">
          {error}
        </p>
      )}
      {statusMessage && (
        <p className="mt-3 flex items-center gap-1.5 rounded-xl bg-mint-bg px-3.5 py-2 text-xs font-medium text-primary">
          <CheckCircle2 className="h-4 w-4 text-secondary" aria-hidden="true" />
          <span>{statusMessage}</span>
        </p>
      )}

      <ProfilePhotoCropModal
        isOpen={cropModalOpen}
        imageSrc={selectedSrc}
        onCancel={() => {
          setCropModalOpen(false);
          setSelectedSrc(null);
          if (fileInputRef.current) fileInputRef.current.value = '';
        }}
        onSaveCropped={handleSaveCropped}
        saving={uploading}
      />

      <ConfirmDialog
        open={removeConfirmOpen}
        title="Remove Profile Photo?"
        message="Your circular profile image will be permanently removed and replaced with your initials avatar across FreshBulk."
        confirmLabel="Remove Photo"
        variant="danger"
        loading={uploading}
        onCancel={() => setRemoveConfirmOpen(false)}
        onConfirm={handleRemovePhoto}
      />
    </div>
  );
}
