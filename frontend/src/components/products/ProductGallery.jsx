import { useState } from 'react';
import { ZoomIn } from 'lucide-react';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../../utils/imageFallback';
import Modal from '../common/Modal';

export default function ProductGallery({ images = [], productName = 'Wholesale vegetable' }) {
  const safeImages =
    images && images.length > 0
      ? images
      : [{ id: 'fallback', imageUrl: FALLBACK_PRODUCT_IMAGE, altText: productName }];

  const [selectedIndex, setSelectedIndex] = useState(0);
  const [zoomOpen, setZoomOpen] = useState(false);

  const activeImage = safeImages[selectedIndex] || safeImages[0];

  return (
    <div className="space-y-3">
      <div className="group relative overflow-hidden rounded-2xl border border-gray-200 bg-mint-bg shadow-xs">
        <img
          src={getProductImageSrc(activeImage?.imageUrl)}
          alt={activeImage?.altText || productName}
          onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
          className="h-80 w-full object-cover transition duration-300 group-hover:scale-105 sm:h-96"
        />
        <button
          type="button"
          onClick={() => setZoomOpen(true)}
          aria-label={`Zoom image of ${productName}`}
          className="absolute bottom-3 right-3 inline-flex items-center gap-1.5 rounded-xl bg-white/95 px-3 py-1.5 text-xs font-semibold text-dark shadow-sm transition hover:bg-white"
        >
          <ZoomIn className="h-4 w-4 text-primary" aria-hidden="true" />
          Zoom
        </button>
      </div>

      {safeImages.length > 1 && (
        <div className="flex flex-wrap gap-2.5">
          {safeImages.map((img, idx) => (
            <button
              key={img.id || idx}
              type="button"
              onClick={() => setSelectedIndex(idx)}
              aria-label={`View image ${idx + 1} of ${productName}`}
              className={`overflow-hidden rounded-xl border-2 transition ${
                idx === selectedIndex ? 'border-primary ring-2 ring-primary/20' : 'border-gray-200'
              }`}
            >
              <img
                src={getProductImageSrc(img.imageUrl)}
                alt={img.altText || `${productName} thumbnail ${idx + 1}`}
                onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                className="h-16 w-20 object-cover"
              />
            </button>
          ))}
        </div>
      )}

      <Modal isOpen={zoomOpen} onClose={() => setZoomOpen(false)} title={productName} maxWidth="max-w-2xl">
        <img
          src={getProductImageSrc(activeImage?.imageUrl)}
          alt={activeImage?.altText || productName}
          onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
          className="max-h-[70vh] w-full rounded-xl object-contain bg-mint-bg"
        />
      </Modal>
    </div>
  );
}
