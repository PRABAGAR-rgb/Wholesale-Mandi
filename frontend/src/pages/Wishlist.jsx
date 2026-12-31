import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Heart, LogIn, PackageCheck, ShoppingCart, Trash2 } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import EmptyState from '../components/common/EmptyState';
import Badge from '../components/common/Badge';
import { ROUTES } from '../constants/routes';
import { useAuth } from '../hooks/useAuth';
import { useWishlist } from '../hooks/useWishlist';
import { useCart } from '../hooks/useCart';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../utils/currencyFormatter';
import { FALLBACK_PRODUCT_IMAGE, getProductImageSrc, handleImageError } from '../utils/imageFallback';

export default function Wishlist() {
  const { isAuthenticated } = useAuth();
  const { items, loading, error, isCustomer, removeItem, refreshWishlist } = useWishlist();
  const { addItem, moveWishlistToCart, isPersistentDbCart } = useCart();
  const [feedback, setFeedback] = useState('');
  const location = useLocation();

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: 'Wishlist' }]} />

      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-gray-200 pb-6">
        <div>
          <h1 className="font-display text-3xl font-bold text-dark">Saved Wholesale Wishlist</h1>
          <p className="mt-1 text-sm text-muted">
            Keep track of frequently procured vegetables with live catalogue stock status.
          </p>
        </div>

        <Link
          to={ROUTES.PRODUCTS}
          className="rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2 text-sm font-semibold text-primary hover:bg-emerald-100"
        >
          Explore Catalogue
        </Link>
      </div>

      <div className="mt-8">
        {feedback && (
          <div className="mb-4 rounded-xl bg-emerald-50 px-4 py-2.5 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {!isAuthenticated ? (
          <div className="rounded-2xl border border-emerald-200 bg-white p-10 text-center shadow-xs">
            <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-mint-bg text-primary">
              <Heart className="h-6 w-6" aria-hidden="true" />
            </span>
            <h2 className="mt-4 font-display text-xl font-bold text-dark">
              Sign in to view your saved wholesale wishlist
            </h2>
            <p className="mx-auto mt-2 max-w-md text-sm text-muted">
              Customer accounts save wishlist items directly in FreshBulk so they remain accessible across devices.
            </p>
            <div className="mt-6 flex flex-wrap justify-center gap-3">
              <Link
                to={ROUTES.LOGIN}
                state={{ from: location }}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
              >
                <LogIn className="h-4 w-4" aria-hidden="true" />
                Sign In as Customer
              </Link>
              <Link
                to={ROUTES.REGISTER_CUSTOMER}
                className="inline-flex items-center rounded-xl border border-gray-200 px-5 py-2.5 text-sm font-semibold text-dark hover:border-primary"
              >
                Create Customer Account
              </Link>
            </div>
          </div>
        ) : !isCustomer ? (
          <EmptyState
            icon={Heart}
            title="Customer Account Required"
            description="Wishlist management is available exclusively for customer buyer accounts."
          />
        ) : loading ? (
          <LoadingSkeleton count={4} />
        ) : error ? (
          <ErrorState title="Could not load wishlist" message={error} onRetry={refreshWishlist} />
        ) : items.length === 0 ? (
          <EmptyState
            icon={Heart}
            title="Your wholesale wishlist is empty"
            description="Save vegetables from the catalogue to quickly monitor pricing and availability."
            action={
              <Link
                to={ROUTES.PRODUCTS}
                className="inline-flex items-center rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
              >
                Shop Vegetables
              </Link>
            }
          />
        ) : (
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {items.map((item) => (
              <article
                key={item.id}
                className="flex flex-col overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-xs"
              >
                <Link to={`${ROUTES.PRODUCTS}/${item.slug}`} className="block h-44 bg-mint-bg">
                  <img
                    src={getProductImageSrc(item.primaryImageUrl)}
                    alt={item.productName}
                    onError={handleImageError(FALLBACK_PRODUCT_IMAGE)}
                    className="h-full w-full object-cover"
                  />
                </Link>

                <div className="flex flex-1 flex-col p-4">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-semibold text-primary">{item.categoryName}</span>
                    <Badge variant={item.inStock ? 'green' : 'red'}>
                      <PackageCheck className="h-3 w-3" aria-hidden="true" />
                      {item.inStock ? 'Available' : 'Out of Stock'}
                    </Badge>
                  </div>

                  <Link
                    to={`${ROUTES.PRODUCTS}/${item.slug}`}
                    className="mt-2 font-display text-base font-bold text-dark hover:text-primary"
                  >
                    {item.productName}
                  </Link>

                  <p className="mt-1 font-display text-lg font-bold text-primary">
                    {formatCurrency(item.basePrice)}/{formatUnitLabel(item.baseUnit)}
                  </p>
                  <p className="text-xs text-muted">
                    Min. order: {formatQuantity(item.minimumOrderQuantity, item.baseUnit)}
                  </p>

                  <div className="mt-auto flex items-center gap-2 pt-4">
                    <button
                      type="button"
                      disabled={!item.inStock}
                      onClick={async () => {
                        const res = isPersistentDbCart
                          ? await moveWishlistToCart(item.productId, item.minimumOrderQuantity)
                          : await addItem(
                              {
                                id: item.productId,
                                slug: item.slug,
                                name: item.productName,
                                sku: item.sku,
                                categoryName: item.categoryName,
                                categorySlug: item.categorySlug,
                                supplierName: item.supplierName,
                                baseUnit: item.baseUnit,
                                basePrice: item.basePrice,
                                minimumOrderQuantity: item.minimumOrderQuantity,
                                quantityIncrement: item.minimumOrderQuantity,
                                availableStock: item.availableStock,
                                inStock: item.inStock,
                                primaryImageUrl: item.primaryImageUrl,
                              },
                              item.minimumOrderQuantity
                            );
                        if (res?.ok) {
                          setFeedback(`${item.productName} moved to your wholesale cart.`);
                          await refreshWishlist();
                        } else if (res?.message) {
                          setFeedback(res.message);
                        }
                      }}
                      className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-primary px-3 py-2 text-xs font-semibold text-white hover:bg-primary-dark disabled:cursor-not-allowed disabled:bg-gray-300"
                    >
                      <ShoppingCart className="h-3.5 w-3.5" aria-hidden="true" />
                      {isPersistentDbCart ? 'Move to Cart' : 'Add to Cart Preview'}
                    </button>

                    <button
                      type="button"
                      onClick={() => removeItem(item.productId)}
                      aria-label={`Remove ${item.productName} from wishlist`}
                      className="inline-flex h-9 w-9 items-center justify-center rounded-xl border border-gray-200 text-muted hover:border-red-200 hover:bg-red-50 hover:text-danger"
                    >
                      <Trash2 className="h-4 w-4" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
