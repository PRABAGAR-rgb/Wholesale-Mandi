import { useEffect, useState } from 'react';
import { documentService } from '../../services/documentService';

const photoBlobCache = new Map();

function getInitials(fullName = '') {
  return (
    fullName
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part[0]?.toUpperCase() || '')
      .join('') || 'FB'
  );
}

/**
 * Circular avatar that securely fetches authenticated user photos via Axios Bearer token
 * and falls back cleanly to user initials when no photo exists or cannot be loaded.
 */
export default function ProfileAvatar({
  src,
  fullName = '',
  size = 'md',
  className = '',
  alt,
}) {
  const [resolvedUrl, setResolvedUrl] = useState(() => {
    if (!src) return null;
    if (src.startsWith('data:') || src.startsWith('blob:') || src.startsWith('http://') || src.startsWith('https://')) {
      return src;
    }
    return photoBlobCache.get(src) || null;
  });

  useEffect(() => {
    let active = true;
    if (!src) {
      setResolvedUrl(null);
      return () => {
        active = false;
      };
    }
    if (src.startsWith('data:') || src.startsWith('blob:') || src.startsWith('http://') || src.startsWith('https://')) {
      setResolvedUrl(src);
      return () => {
        active = false;
      };
    }
    const cached = photoBlobCache.get(src);
    if (cached) {
      setResolvedUrl(cached);
      return () => {
        active = false;
      };
    }

    documentService
      .fetchAuthenticatedPhotoBlob(src)
      .then((blob) => {
        if (!active || !blob) return;
        const objectUrl = URL.createObjectURL(blob);
        photoBlobCache.set(src, objectUrl);
        setResolvedUrl(objectUrl);
      })
      .catch(() => {
        if (active) setResolvedUrl(null);
      });

    return () => {
      active = false;
    };
  }, [src]);

  const sizeClasses = {
    xs: 'h-6 w-6 text-[10px]',
    sm: 'h-7 w-7 text-xs',
    md: 'h-9 w-9 text-xs',
    lg: 'h-14 w-14 text-base',
    xl: 'h-24 w-24 text-2xl',
  }[size] || 'h-9 w-9 text-xs';

  return (
    <span
      className={`inline-flex shrink-0 items-center justify-center overflow-hidden rounded-full bg-primary font-bold text-white shadow-xs ${sizeClasses} ${className}`}
    >
      {resolvedUrl ? (
        <img
          src={resolvedUrl}
          alt={alt || `${fullName || 'User'} profile photo`}
          className="h-full w-full object-cover"
          onError={() => setResolvedUrl(null)}
        />
      ) : (
        <span aria-hidden="true">{getInitials(fullName)}</span>
      )}
    </span>
  );
}
