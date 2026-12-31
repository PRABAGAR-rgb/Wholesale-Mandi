import { Link } from 'react-router-dom';
import { ShoppingBag, ArrowRight, X } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { useCart } from '../../hooks/useCart';
import { formatCurrency, formatQuantity } from '../../utils/currencyFormatter';

export default function CartPreview({ isOpen, onClose }) {
  const { items, estimatedSubtotal, isPersistentDbCart, removeItem } = useCart();

  if (!isOpen) return null;

  return (
    <div
      role="region"
      aria-label="Cart Preview"
      className="absolute right-0 top-full z-50 mt-2 w-80 rounded-2xl border border-gray-200 bg-white p-4 shadow-xl sm:w-96"
    >
      <div className="flex items-center justify-between border-b border-gray-100 pb-2.5">
        <span className="inline-flex items-center gap-2 font-display text-sm font-bold text-dark">
          <ShoppingBag className="h-4 w-4 text-primary" aria-hidden="true" />
          {isPersistentDbCart ? `Wholesale Cart (${items.length})` : `Wholesale Cart Preview (${items.length})`}
        </span>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close cart preview"
          className="rounded-lg p-1 text-muted hover:bg-gray-100 hover:text-dark"
        >
          <X className="h-4 w-4" aria-hidden="true" />
        </button>
      </div>

      {items.length === 0 ? (
        <div className="py-6 text-center text-sm text-muted">
          Your cart is empty. Browse wholesale vegetables to add bulk quantities.
        </div>
      ) : (
        <>
          <ul className="mt-3 max-h-60 space-y-2.5 overflow-y-auto pr-1">
            {items.map((item) => (
              <li
                key={item.productId}
                className="flex items-center justify-between gap-2 rounded-xl bg-surface p-2.5 text-xs"
              >
                <div className="min-w-0">
                  <Link
                    to={`${ROUTES.PRODUCTS}/${item.slug}`}
                    onClick={onClose}
                    className="block truncate font-semibold text-dark hover:text-primary"
                  >
                    {item.name}
                  </Link>
                  <span className="text-muted">
                    {formatQuantity(item.quantity, item.baseUnit)}
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  <span className="font-semibold text-primary">
                    {formatCurrency(item.estimatedSubtotal)}
                  </span>
                  <button
                    type="button"
                    onClick={() => removeItem(item.productId)}
                    aria-label={`Remove ${item.name}`}
                    className="text-muted hover:text-danger"
                  >
                    <X className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              </li>
            ))}
          </ul>

          <div className="mt-3 border-t border-gray-100 pt-3">
            <div className="flex items-center justify-between text-sm font-bold text-dark">
              <span>{isPersistentDbCart ? 'Wholesale Subtotal' : 'Estimated Subtotal'}</span>
              <span className="text-primary">{formatCurrency(estimatedSubtotal)}</span>
            </div>
            <p className="mt-1 text-[11px] text-muted">
              {isPersistentDbCart
                ? 'Live catalogue prices & stock verified.'
                : 'Estimate only — sign in to save cart & proceed to checkout.'}
            </p>
            <Link
              to={ROUTES.CART}
              onClick={onClose}
              className="mt-3 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white transition hover:bg-primary-dark"
            >
              {isPersistentDbCart ? 'Open Wholesale Cart' : 'Open Full Cart Preview'}
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          </div>
        </>
      )}
    </div>
  );
}
