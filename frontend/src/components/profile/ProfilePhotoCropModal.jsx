import { useCallback, useState } from 'react';
import Cropper from 'react-easy-crop';
import { RotateCcw, RotateCw, X, ZoomIn, ZoomOut } from 'lucide-react';
import Button from '../common/Button';

async function createCropped512ImageBlob(imageSrc, pixelCrop, rotation = 0) {
  const image = await new Promise((resolve, reject) => {
    const img = new Image();
    img.addEventListener('load', () => resolve(img));
    img.addEventListener('error', (err) => reject(err));
    img.src = imageSrc;
  });

  const rad = (rotation * Math.PI) / 180;
  const sin = Math.abs(Math.sin(rad));
  const cos = Math.abs(Math.cos(rad));
  const bBoxW = image.width * cos + image.height * sin;
  const bBoxH = image.width * sin + image.height * cos;

  const tempCanvas = document.createElement('canvas');
  tempCanvas.width = Math.round(bBoxW);
  tempCanvas.height = Math.round(bBoxH);
  const tCtx = tempCanvas.getContext('2d');
  tCtx.translate(bBoxW / 2, bBoxH / 2);
  tCtx.rotate(rad);
  tCtx.drawImage(image, -image.width / 2, -image.height / 2);

  const outCanvas = document.createElement('canvas');
  outCanvas.width = 512;
  outCanvas.height = 512;
  const oCtx = outCanvas.getContext('2d');
  oCtx.fillStyle = '#FFFFFF';
  oCtx.fillRect(0, 0, 512, 512);
  oCtx.drawImage(
    tempCanvas,
    pixelCrop.x,
    pixelCrop.y,
    pixelCrop.width,
    pixelCrop.height,
    0,
    0,
    512,
    512
  );

  return new Promise((resolve, reject) => {
    outCanvas.toBlob(
      (blob) => {
        if (!blob) {
          reject(new Error('Unable to generate cropped image.'));
          return;
        }
        resolve(new File([blob], 'profile-photo.jpg', { type: 'image/jpeg' }));
      },
      'image/jpeg',
      0.92
    );
  });
}

export default function ProfilePhotoCropModal({ isOpen, imageSrc, onCancel, onSaveCropped, saving }) {
  const [crop, setCrop] = useState({ x: 0, y: 0 });
  const [zoom, setZoom] = useState(1);
  const [rotation, setRotation] = useState(0);
  const [croppedAreaPixels, setCroppedAreaPixels] = useState(null);
  const [cropError, setCropError] = useState('');

  const onCropComplete = useCallback((_, areaPixels) => {
    setCroppedAreaPixels(areaPixels);
  }, []);

  if (!isOpen || !imageSrc) return null;

  const handleConfirm = async () => {
    setCropError('');
    try {
      const area = croppedAreaPixels || { x: 0, y: 0, width: 512, height: 512 };
      const croppedFile = await createCropped512ImageBlob(imageSrc, area, rotation);
      await onSaveCropped(croppedFile);
    } catch (err) {
      setCropError(err?.message || 'Failed to crop selected image.');
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="crop-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-xs"
    >
      <div className="w-full max-w-lg rounded-2xl border border-gray-100 bg-white p-6 shadow-2xl">
        <div className="flex items-center justify-between border-b border-gray-100 pb-3">
          <div>
            <h3 id="crop-modal-title" className="font-display text-lg font-bold text-dark">
              Adjust Profile Photo
            </h3>
            <p className="text-xs text-muted">Drag to center, zoom, and rotate before saving (512 × 512 px)</p>
          </div>
          <button
            type="button"
            onClick={onCancel}
            aria-label="Close crop dialog"
            className="rounded-lg p-1.5 text-muted hover:bg-gray-100 hover:text-dark cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="relative mt-4 h-72 w-full overflow-hidden rounded-xl bg-gray-900">
          <Cropper
            image={imageSrc}
            crop={crop}
            zoom={zoom}
            rotation={rotation}
            aspect={1}
            cropShape="round"
            showGrid={false}
            onCropChange={setCrop}
            onZoomChange={setZoom}
            onRotationChange={setRotation}
            onCropComplete={onCropComplete}
          />
        </div>

        <div className="mt-4 space-y-3 rounded-xl bg-surface p-3.5">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setZoom((z) => Math.max(1, +(z - 0.2).toFixed(2)))}
              aria-label="Zoom out"
              className="rounded-lg border border-gray-200 bg-white p-1.5 text-dark hover:bg-mint-bg cursor-pointer"
            >
              <ZoomOut className="h-4 w-4" />
            </button>
            <label htmlFor="photo-zoom-slider" className="sr-only">Zoom</label>
            <input
              id="photo-zoom-slider"
              type="range"
              min={1}
              max={3}
              step={0.05}
              value={zoom}
              onChange={(e) => setZoom(Number(e.target.value))}
              className="h-1.5 flex-1 accent-primary"
            />
            <button
              type="button"
              onClick={() => setZoom((z) => Math.min(3, +(z + 0.2).toFixed(2)))}
              aria-label="Zoom in"
              className="rounded-lg border border-gray-200 bg-white p-1.5 text-dark hover:bg-mint-bg cursor-pointer"
            >
              <ZoomIn className="h-4 w-4" />
            </button>
          </div>

          <div className="flex items-center justify-between gap-2 text-xs">
            <span className="font-semibold text-dark">Rotate ({rotation}°)</span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setRotation((r) => (r - 90 + 360) % 360)}
                className="inline-flex items-center gap-1 rounded-lg border border-gray-200 bg-white px-2.5 py-1 font-medium text-dark hover:bg-mint-bg cursor-pointer"
              >
                <RotateCcw className="h-3.5 w-3.5" />
                -90°
              </button>
              <button
                type="button"
                onClick={() => setRotation((r) => (r + 90) % 360)}
                className="inline-flex items-center gap-1 rounded-lg border border-gray-200 bg-white px-2.5 py-1 font-medium text-dark hover:bg-mint-bg cursor-pointer"
              >
                <RotateCw className="h-3.5 w-3.5" />
                +90°
              </button>
            </div>
          </div>
        </div>

        {cropError && (
          <p className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-xs font-medium text-danger">{cropError}</p>
        )}

        <div className="mt-5 flex justify-end gap-2.5">
          <Button type="button" variant="outline" size="sm" onClick={onCancel} disabled={saving}>
            Cancel
          </Button>
          <Button type="button" variant="primary" size="sm" onClick={handleConfirm} disabled={saving}>
            {saving ? 'Saving Photo...' : 'Save Cropped Photo'}
          </Button>
        </div>
      </div>
    </div>
  );
}
