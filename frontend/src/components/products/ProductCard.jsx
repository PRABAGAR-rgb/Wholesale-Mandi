import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Leaf, PackageCheck, ShoppingCart, Store, Tag } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { useCart } from '../../hooks/useCart';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../../utils/imageFallback';
import Badge from '../common/Badge';
import WishlistButton from '../wishlist/WishlistButton';

function formatGrade(grade) {
  if (!grade) return 'Standard';
  return String(grade).replace('_', ' ');
}

export default function ProductCard({ product, onFeedback }) {
  const { addItem, isPersistentDbCart } = useCart();
  const [addedFeedback, setAddedFeedback] = useState(false);

  const unitLabel = formatUnitLabel(product.baseUnit);
  const priceText = `${formatCurrency(product.basePrice)}/${unitLabel}`;
  const inStock = Boolean(product.inStock && Number(product.availableStock) > 0);
  const detailUrl = `${ROUTES.PRODUCTS}/${product.slug}`;

  const handleAddPreview = async () => {
    if (!inStock) return;
    const res = await addItem(product, product.minimumOrderQuantity);
    if (res?.ok) {
      setAddedFeedback(true);
      setTimeout(() => setAddedFeedback(false), 1800);
    }
    if (onFeedback && res?.message) {
      onFeedback({ type: res.ok ? 'success' : 'error', message: res.message });
    }
  };

  return (
    <article className="group flex h-full flex-col overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-sm transition hover:-translate-y-0.5 hover:border-emerald-300 hover:shadow-md">
      {/* Product Image */}
      <div className="relative h-48 w-full overflow-hidden bg-mint-bg">
        <Link to={detailUrl} className="block h-full w-full">
          <img
            src={getProductImageSrc(product.primaryImageUrl)}
            alt={product.name}
            loading="lazy"
            onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
            className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
          />
        </Link>

        {/* Top Badges */}
        <div className="pointer-events-none absolute left-3 top-3 flex flex-wrap gap-1.5">
          {product.organic && (
            <Badge variant="organic">
              <Leaf className="h-3 w-3" aria-hidden="true" />
              Organic
            </Badge>
          )}
          <Badge variant="green" className="bg-white/95 backdrop-blur">
            {formatGrade(product.qualityGrade)}
          </Badge>
        </div>

        {/* Wishlist Button */}
        <div className="absolute right-3 top-3">
          <WishlistButton product={product} onFeedback={onFeedback} />
        </div>
      </div>

      {/* Product Body */}
      <div className="flex flex-1 flex-col p-4">
        <div className="flex items-center justify-between gap-2 text-xs text-muted">
          <Link
            to={`${ROUTES.CATEGORIES}/${product.categorySlug}`}
            className="font-semibold text-primary hover:underline"
          >
            {product.categoryName}
          </Link>
          <span
            className={`inline-flex items-center gap-1 font-semibold ${
              inStock ? 'text-emerald-700' : 'text-danger'
            }`}
          >
            <PackageCheck className="h-3.5 w-3.5" aria-hidden="true" />
            {inStock ? 'Available' : 'Out of Stock'}
          </span>
        </div>

        <Link to={detailUrl} className="mt-1.5 block">
          <h3 className="line-clamp-1 font-display text-base font-bold text-dark transition group-hover:text-primary">
            {product.name}
          </h3>
        </Link>

        {product.supplierName && (
          <p className="mt-1 inline-flex items-center gap-1 text-xs text-muted">
            <Store className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
            <span className="truncate">{product.supplierName}</span>
          </p>
        )}

        <div className="mt-3 rounded-xl bg-surface p-3">
          <div className="flex items-baseline justify-between gap-2">
            <div>
              <span className="font-display text-lg font-bold text-primary">{priceText}</span>
              {product.lowestBulkPrice &&
                Number(product.lowestBulkPrice) < Number(product.basePrice) && (
                  <p className="mt-0.5 inline-flex items-center gap-1 text-xs font-semibold text-amber-700">
                    <Tag className="h-3 w-3" aria-hidden="true" />
                    Bulk from {formatCurrency(product.lowestBulkPrice)}/{unitLabel}
                  </p>
                )}
            </div>
          </div>
          <p className="mt-1 text-xs text-muted">
            Minimum order:{' '}
            <span className="font-semibold text-dark">
              {formatQuantity(product.minimumOrderQuantity, product.baseUnit)}
            </span>
          </p>
        </div>

        <div className="mt-auto grid grid-cols-2 gap-2 pt-4">
          <Link
            to={detailUrl}
            className="inline-flex items-center justify-center rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs font-semibold text-dark transition hover:border-primary hover:text-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            View Details
          </Link>
          <button
            type="button"
            onClick={handleAddPreview}
            disabled={!inStock}
            className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-primary px-3 py-2 text-xs font-semibold text-white transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:cursor-not-allowed disabled:bg-gray-300"
          >
            {addedFeedback ? (
              <>
                <Check className="h-3.5 w-3.5" aria-hidden="true" />
                Added
              </>
            ) : (
              <>
                <ShoppingCart className="h-3.5 w-3.5" aria-hidden="true" />
                {isPersistentDbCart ? 'Add to Cart' : 'Cart Preview'}
              </>
            )}
          </button>
        </div>
      </div>
    </article>
  );
}
