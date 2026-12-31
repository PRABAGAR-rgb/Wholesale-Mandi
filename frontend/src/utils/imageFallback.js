export const FALLBACK_PRODUCT_IMAGE = '/assets/fallback-vegetable.svg';
export const FALLBACK_CATEGORY_IMAGE = '/assets/fallback-category.svg';

function getBackendOrigin() {
  const apiUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';
  try {
    return new URL(apiUrl).origin;
  } catch {
    return 'http://localhost:8080';
  }
}

export function getProductImageSrc(url) {
  if (!url || !String(url).trim()) {
    return FALLBACK_PRODUCT_IMAGE;
  }
  const trimmed = String(url).trim();
  if (trimmed.startsWith('/api/v1/')) {
    return `${getBackendOrigin()}${trimmed}`;
  }
  return trimmed;
}

export function getCategoryImageSrc(url) {
  return url && String(url).trim() ? url : FALLBACK_CATEGORY_IMAGE;
}

export function handleImageError(fallbackUrl = FALLBACK_PRODUCT_IMAGE) {
  return (event) => {
    const img = event.currentTarget;
    if (img.dataset.fallbackApplied === 'true') {
      return;
    }
    img.dataset.fallbackApplied = 'true';
    img.src = fallbackUrl;
  };
}
