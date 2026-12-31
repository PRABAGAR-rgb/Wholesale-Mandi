import { Link } from 'react-router-dom';
import { Heart, Trash2 } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../../utils/imageFallback';
import QuantitySelector from '../products/QuantitySelector';

export default function CartItem({
  item,
  onQuantityChange,
  onRemove,
  onMoveToWishlist,
  isPersistentDbCart = false,
}) {
  return (
    <div className="flex flex-col gap-4 rounded-2xl border border-gray-200 bg-white p-4 shadow-sm sm:flex-row sm:items-center sm:justify-between">
      <div className="flex items-start gap-4">
        <Link to={`${ROUTES.PRODUCTS}/${item.slug}`} className="shrink-0">
          <img
            src={getProductImageSrc(item.primaryImageUrl)}
            alt={item.name}
            onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
            className="h-20 w-24 rounded-xl border border-gray-100 bg-mint-bg object-cover"
          />
        </Link>

        <div>
          <Link
            to={`${ROUTES.PRODUCTS}/${item.slug}`}
            className="font-display text-base font-bold text-dark hover:text-primary"
          >
            {item.name}
          </Link>
          <p className="mt-0.5 text-xs text-muted">
            {item.categoryName} · Supplier: {item.supplierName}
          </p>
          <p className="mt-1 text-xs text-muted">
            Min. order: {formatQuantity(item.minimumOrderQuantity, item.baseUnit)} · Base price:{' '}
            {formatCurrency(item.basePrice)}/{formatUnitLabel(item.baseUnit)}
            {Number(item.availableStock ?? 0) > 0 && (
              <> · Stock: {formatQuantity(item.availableStock, item.baseUnit)}</>
            )}
          </p>
          {item.applicableTier && (
            <span className="mt-1.5 inline-block rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
              Bulk tier rate: {formatCurrency(item.applicableUnitPrice)}/{formatUnitLabel(item.baseUnit)}
            </span>
          )}
          {item.availabilityMessage ? (
            <p className="mt-1 text-xs font-semibold text-danger">{item.availabilityMessage}</p>
          ) : (
            !item.inStock && (
              <p className="mt-1 text-xs font-semibold text-danger">
                Currently out of stock in the active catalogue.
              </p>
            )
          )}
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-4 sm:justify-end">
        <QuantitySelector
          compact
          value={item.quantity}
          min={item.minimumOrderQuantity}
          step={item.quantityIncrement}
          max={item.availableStock}
          unit={item.baseUnit}
          disabled={!item.inStock}
          onChange={(nextQty) => onQuantityChange(item.productId, nextQty)}
        />

        <div className="text-right">
          <p className="text-xs text-muted">
            {isPersistentDbCart ? 'Line subtotal' : 'Estimated subtotal'}
          </p>
          <p className="font-display text-lg font-bold text-primary">
            {formatCurrency(item.estimatedSubtotal)}
          </p>
          {item.estimatedSavings > 0 && (
            <p className="text-xs font-medium text-emerald-700">
              Bulk savings: {formatCurrency(item.estimatedSavings)}
            </p>
          )}
          {isPersistentDbCart && Number(item.lineTaxAmount || 0) > 0 && (
            <p className="text-[11px] text-muted">
              +{formatCurrency(item.lineTaxAmount)} tax ({item.taxRate}%)
            </p>
          )}
        </div>

        <div className="flex items-center gap-2">
          {isPersistentDbCart && onMoveToWishlist && (
            <button
              type="button"
              onClick={() => onMoveToWishlist(item.productId)}
              title="Move to Wishlist"
              aria-label={`Move ${item.name} to wishlist`}
              className="inline-flex h-9 w-9 items-center justify-center rounded-xl border border-gray-200 text-muted transition hover:border-emerald-200 hover:bg-mint-bg hover:text-primary"
            >
              <Heart className="h-4 w-4" aria-hidden="true" />
            </button>
          )}

          <button
            type="button"
            onClick={() => onRemove(item.productId)}
            aria-label={`Remove ${item.name} from cart`}
            className="inline-flex h-9 w-9 items-center justify-center rounded-xl border border-gray-200 text-muted transition hover:border-red-200 hover:bg-red-50 hover:text-danger"
          >
            <Trash2 className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      </div>
    </div>
  );
}
