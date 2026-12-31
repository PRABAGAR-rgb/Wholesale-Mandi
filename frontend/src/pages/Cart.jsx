import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Info,
  LogIn,
  RefreshCw,
  ShoppingCart,
  Trash2,
} from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import EmptyState from '../components/common/EmptyState';
import CartItem from '../components/cart/CartItem';
import LoadingSpinner from '../components/common/LoadingSpinner';
import { ROUTES } from '../constants/routes';
import { useCart } from '../hooks/useCart';
import { formatCurrency } from '../utils/currencyFormatter';

export default function Cart() {
  const location = useLocation();
  const {
    items,
    baseSubtotal,
    estimatedSubtotal,
    estimatedSavings,
    taxAmount,
    estimatedDeliveryCharge,
    estimatedTotal,
    checkoutEligible,
    isPersistentDbCart,
    cartLoading,
    isRevalidating,
    revalidationWarnings,
    updateItemQuantity,
    removeItem,
    clearCart,
    moveToWishlist,
    revalidateCart,
  } = useCart();

  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    revalidateCart();
  }, [revalidateCart]);

  const handleQuantityChange = async (productId, nextQty) => {
    const res = await updateItemQuantity(productId, nextQty);
    if (res && !res.ok && res.message) {
      setFeedback({ type: 'error', message: res.message });
    } else {
      setFeedback(null);
    }
  };

  const handleMoveToWishlist = async (productId) => {
    const res = await moveToWishlist(productId);
    if (res?.message) {
      setFeedback({ type: res.ok ? 'success' : 'error', message: res.message });
    }
  };

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: isPersistentDbCart ? 'Wholesale Cart' : 'Cart Preview' }]} />

      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-gray-200 pb-6">
        <div>
          <h1 className="font-display text-3xl font-bold text-dark">
            {isPersistentDbCart ? 'Wholesale Shopping Cart' : 'Wholesale Cart Preview'}
          </h1>
          <p className="mt-1 text-sm text-muted">
            {isPersistentDbCart
              ? 'Persistent customer cart synced with live Arun Wholesale Mandi pricing tiers and batch stock.'
              : 'Review selected wholesale quantities and estimated bulk pricing tiers.'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          {items.length > 0 && (
            <>
              <button
                type="button"
                onClick={revalidateCart}
                disabled={isRevalidating}
                className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-xs font-semibold text-dark hover:border-primary disabled:opacity-50"
              >
                <RefreshCw
                  className={`h-3.5 w-3.5 ${isRevalidating ? 'animate-spin text-primary' : ''}`}
                  aria-hidden="true"
                />
                Refresh Prices &amp; Stock
              </button>
              <button
                type="button"
                onClick={clearCart}
                className="inline-flex items-center gap-1.5 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2 text-xs font-semibold text-danger hover:bg-red-100"
              >
                <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                {isPersistentDbCart ? 'Clear Cart' : 'Clear Preview'}
              </button>
            </>
          )}
        </div>
      </div>

      {!isPersistentDbCart && (
        <div className="mt-6 flex items-start gap-3 rounded-2xl border border-amber-200 bg-amber-50/80 p-4 text-sm text-amber-950">
          <Info className="mt-0.5 h-5 w-5 shrink-0 text-amber-700" aria-hidden="true" />
          <p className="font-medium">
            Cart preview — final prices, availability and delivery charges will be confirmed when
            checkout is available. Sign in with a customer account to save your wholesale cart and place Cash on Delivery orders.
          </p>
        </div>
      )}

      {revalidationWarnings.length > 0 && (
        <div className="mt-4 rounded-2xl border border-red-200 bg-red-50 p-4 text-xs text-danger">
          <p className="inline-flex items-center gap-1.5 font-bold">
            <AlertCircle className="h-4 w-4" aria-hidden="true" />
            Catalogue updates detected:
          </p>
          <ul className="mt-1.5 list-disc space-y-0.5 pl-5">
            {revalidationWarnings.map((warn, idx) => (
              <li key={idx}>{warn}</li>
            ))}
          </ul>
        </div>
      )}

      {feedback && (
        <div
          role="alert"
          className={`mt-4 rounded-xl px-4 py-2.5 text-sm font-medium ${
            feedback.type === 'success' ? 'bg-emerald-50 text-emerald-800' : 'bg-red-50 text-danger'
          }`}
        >
          {feedback.message}
        </div>
      )}

      <div className="mt-8">
        {cartLoading && items.length === 0 ? (
          <LoadingSpinner label="Loading wholesale cart..." />
        ) : items.length === 0 ? (
          <EmptyState
            icon={ShoppingCart}
            title={isPersistentDbCart ? 'Your wholesale cart is empty' : 'Your cart preview is currently empty'}
            description="Browse fresh wholesale vegetables with live bulk pricing tiers and add quantities starting from MOQ."
            action={
              <Link
                to={ROUTES.PRODUCTS}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
              >
                <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                Browse Vegetables
              </Link>
            }
          />
        ) : (
          <div className="grid grid-cols-1 gap-8 lg:grid-cols-12">
            <div className="space-y-4 lg:col-span-8">
              {items.map((item) => (
                <CartItem
                  key={item.productId}
                  item={item}
                  isPersistentDbCart={isPersistentDbCart}
                  onQuantityChange={handleQuantityChange}
                  onRemove={removeItem}
                  onMoveToWishlist={isPersistentDbCart ? handleMoveToWishlist : undefined}
                />
              ))}
            </div>

            <aside className="lg:col-span-4">
              <div className="sticky top-24 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
                <h2 className="font-display text-lg font-bold text-dark">
                  {isPersistentDbCart ? 'Wholesale Order Summary' : 'Estimated Preview Summary'}
                </h2>

                <dl className="mt-4 space-y-3 border-b border-gray-100 pb-4 text-sm">
                  <div className="flex items-center justify-between">
                    <dt className="text-muted">Items selected</dt>
                    <dd className="font-semibold text-dark">{items.length}</dd>
                  </div>
                  {baseSubtotal > estimatedSubtotal && (
                    <div className="flex items-center justify-between">
                      <dt className="text-muted">Base price total</dt>
                      <dd className="font-medium text-muted line-through">
                        {formatCurrency(baseSubtotal)}
                      </dd>
                    </div>
                  )}
                  {estimatedSavings > 0 && (
                    <div className="flex items-center justify-between text-emerald-700">
                      <dt>Wholesale bulk savings</dt>
                      <dd className="font-semibold">-{formatCurrency(estimatedSavings)}</dd>
                    </div>
                  )}
                  <div className="flex items-center justify-between">
                    <dt className="text-muted">Wholesale subtotal</dt>
                    <dd className="font-semibold text-dark">{formatCurrency(estimatedSubtotal)}</dd>
                  </div>
                  {isPersistentDbCart && (
                    <>
                      <div className="flex items-center justify-between">
                        <dt className="text-muted">Configured tax</dt>
                        <dd className="font-semibold text-dark">{formatCurrency(taxAmount)}</dd>
                      </div>
                      <div className="flex items-center justify-between">
                        <dt className="text-muted">Est. delivery (default address)</dt>
                        <dd className="font-semibold text-dark">
                          {estimatedDeliveryCharge > 0
                            ? formatCurrency(estimatedDeliveryCharge)
                            : 'Calculated at checkout'}
                        </dd>
                      </div>
                    </>
                  )}
                </dl>

                <div className="mt-4 flex items-center justify-between">
                  <span className="font-display text-base font-bold text-dark">
                    {isPersistentDbCart ? 'Estimated Total' : 'Estimated Subtotal'}
                  </span>
                  <span className="font-display text-2xl font-bold text-primary">
                    {formatCurrency(isPersistentDbCart ? estimatedTotal : estimatedSubtotal)}
                  </span>
                </div>

                <div className="mt-6 space-y-2.5">
                  {isPersistentDbCart ? (
                    <Link
                      to={checkoutEligible ? ROUTES.CHECKOUT : '#'}
                      onClick={(e) => {
                        if (!checkoutEligible) {
                          e.preventDefault();
                          setFeedback({
                            type: 'error',
                            message:
                              revalidationWarnings[0] ||
                              'Resolve item stock or MOQ warnings before proceeding to checkout.',
                          });
                        }
                      }}
                      className={`flex w-full items-center justify-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold text-white transition ${
                        checkoutEligible
                          ? 'bg-primary hover:bg-primary-dark'
                          : 'cursor-not-allowed bg-gray-300 text-gray-600'
                      }`}
                    >
                      Proceed to Checkout (COD)
                      <ArrowRight className="h-4 w-4" aria-hidden="true" />
                    </Link>
                  ) : (
                    <Link
                      to={ROUTES.LOGIN}
                      state={{ from: location }}
                      className="flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-3 text-sm font-semibold text-white hover:bg-primary-dark"
                    >
                      <LogIn className="h-4 w-4" aria-hidden="true" />
                      Sign In to Checkout
                    </Link>
                  )}

                  <Link
                    to={ROUTES.PRODUCTS}
                    className="flex w-full items-center justify-center gap-2 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2.5 text-sm font-semibold text-primary hover:bg-emerald-100"
                  >
                    Continue Shopping
                  </Link>
                </div>
              </div>
            </aside>
          </div>
        )}
      </div>
    </div>
  );
}
