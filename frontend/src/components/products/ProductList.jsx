import { Link } from 'react-router-dom';
import { Leaf, PackageCheck, ShoppingCart, Store } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { useCart } from '../../hooks/useCart';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../../utils/imageFallback';
import Badge from '../common/Badge';
import WishlistButton from '../wishlist/WishlistButton';

export default function ProductList({ products = [], onFeedback }) {
  const { addItem } = useCart();

  return (
    <div className="space-y-4">
      {products.map((product) => {
        const unitLabel = formatUnitLabel(product.baseUnit);
        const inStock = Boolean(product.inStock && Number(product.availableStock) > 0);
        const detailUrl = `${ROUTES.PRODUCTS}/${product.slug}`;

        return (
          <article
            key={product.id || product.slug}
            className="flex flex-col gap-4 rounded-2xl border border-gray-200 bg-white p-4 shadow-sm transition hover:border-emerald-300 sm:flex-row sm:items-center sm:justify-between"
          >
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
              <Link to={detailUrl} className="shrink-0">
                <img
                  src={getProductImageSrc(product.primaryImageUrl)}
                  alt={product.name}
                  loading="lazy"
                  onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                  className="h-28 w-full rounded-xl border border-gray-100 bg-mint-bg object-cover sm:w-36"
                />
              </Link>

              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <Link
                    to={`${ROUTES.CATEGORIES}/${product.categorySlug}`}
                    className="text-xs font-semibold text-primary hover:underline"
                  >
                    {product.categoryName}
                  </Link>
                  <Badge variant="green">{String(product.qualityGrade || '').replace('_', ' ')}</Badge>
                  {product.organic && (
                    <Badge variant="organic">
                      <Leaf className="h-3 w-3" aria-hidden="true" />
                      Organic
                    </Badge>
                  )}
                </div>

                <Link to={detailUrl}>
                  <h3 className="mt-1 font-display text-lg font-bold text-dark hover:text-primary">
                    {product.name}
                  </h3>
                </Link>

                {product.shortDescription && (
                  <p className="mt-1 line-clamp-2 max-w-xl text-xs text-muted">
                    {product.shortDescription}
                  </p>
                )}

                <div className="mt-2 flex flex-wrap items-center gap-4 text-xs text-muted">
                  <span className="inline-flex items-center gap-1">
                    <Store className="h-3.5 w-3.5" aria-hidden="true" />
                    {product.supplierName}
                  </span>
                  <span>
                    Min. order: <strong className="text-dark">{formatQuantity(product.minimumOrderQuantity, product.baseUnit)}</strong>
                  </span>
                  <span className={`inline-flex items-center gap-1 font-semibold ${inStock ? 'text-emerald-700' : 'text-danger'}`}>
                    <PackageCheck className="h-3.5 w-3.5" aria-hidden="true" />
                    {inStock ? `${formatQuantity(product.availableStock, product.baseUnit)} available` : 'Out of Stock'}
                  </span>
                </div>
              </div>
            </div>

            <div className="flex flex-row items-center justify-between gap-4 border-t border-gray-100 pt-3 sm:flex-col sm:items-end sm:border-t-0 sm:pt-0">
              <div className="text-left sm:text-right">
                <p className="font-display text-xl font-bold text-primary">
                  {formatCurrency(product.basePrice)}/{unitLabel}
                </p>
                {product.lowestBulkPrice && Number(product.lowestBulkPrice) < Number(product.basePrice) && (
                  <p className="text-xs font-semibold text-amber-700">
                    Bulk from {formatCurrency(product.lowestBulkPrice)}/{unitLabel}
                  </p>
                )}
              </div>

              <div className="flex items-center gap-2">
                <WishlistButton product={product} onFeedback={onFeedback} />
                <Link
                  to={detailUrl}
                  className="rounded-xl border border-gray-200 px-3.5 py-2 text-xs font-semibold text-dark transition hover:border-primary hover:text-primary"
                >
                  Details
                </Link>
                <button
                  type="button"
                  disabled={!inStock}
                  onClick={() => {
                    const res = addItem(product, product.minimumOrderQuantity);
                    if (onFeedback && res.message) {
                      onFeedback({ type: res.ok ? 'success' : 'error', message: res.message });
                    }
                  }}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-primary-dark disabled:cursor-not-allowed disabled:bg-gray-300"
                >
                  <ShoppingCart className="h-3.5 w-3.5" aria-hidden="true" />
                  Cart Preview
                </button>
              </div>
            </div>
          </article>
        );
      })}
    </div>
  );
}
