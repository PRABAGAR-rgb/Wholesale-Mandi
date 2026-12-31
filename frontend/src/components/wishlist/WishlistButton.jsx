import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { Heart } from 'lucide-react';
import { useWishlist } from '../../hooks/useWishlist';
import { ROUTES } from '../../constants/routes';

export default function WishlistButton({ product, variant = 'icon', className = '', onFeedback }) {
  const { isWishlisted, toggleWishlist } = useWishlist();
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();

  const productId = product?.id || product?.productId;
  const saved = isWishlisted(productId);

  const handleClick = async (event) => {
    event.preventDefault();
    event.stopPropagation();
    if (busy) return;

    setBusy(true);
    try {
      const result = await toggleWishlist(product);
      if (result.requiresLogin) {
        if (onFeedback) {
          onFeedback({ type: 'info', message: result.message });
        }
        navigate(ROUTES.LOGIN, {
          state: {
            from: location,
            message: 'Sign in with a customer account to save vegetables to your wishlist.',
          },
        });
        return;
      }
      if (onFeedback && result.message) {
        onFeedback({ type: result.ok ? 'success' : 'error', message: result.message });
      }
    } finally {
      setBusy(false);
    }
  };

  if (variant === 'button') {
    return (
      <button
        type="button"
        onClick={handleClick}
        disabled={busy}
        aria-pressed={saved}
        className={`inline-flex items-center justify-center gap-2 rounded-xl border px-4 py-2.5 text-sm font-semibold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-60 ${
          saved
            ? 'border-red-200 bg-red-50 text-danger hover:bg-red-100'
            : 'border-gray-200 bg-white text-dark hover:border-primary hover:text-primary'
        } ${className}`}
      >
        <Heart className={`h-4 w-4 ${saved ? 'fill-current' : ''}`} aria-hidden="true" />
        {saved ? 'Saved in Wishlist' : 'Add to Wishlist'}
      </button>
    );
  }

  return (
    <button
      type="button"
      onClick={handleClick}
      disabled={busy}
      aria-pressed={saved}
      aria-label={saved ? `Remove ${product?.name} from wishlist` : `Save ${product?.name} to wishlist`}
      title={saved ? 'Remove from wishlist' : 'Save to wishlist'}
      className={`inline-flex h-9 w-9 items-center justify-center rounded-full border shadow-sm transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-60 ${
        saved
          ? 'border-red-200 bg-red-50 text-danger hover:bg-red-100'
          : 'border-gray-200 bg-white/95 text-gray-600 hover:border-primary hover:text-primary'
      } ${className}`}
    >
      <Heart className={`h-4 w-4 ${saved ? 'fill-current' : ''}`} aria-hidden="true" />
    </button>
  );
}
