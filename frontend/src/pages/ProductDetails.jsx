import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, Leaf, PackageCheck, ShoppingCart, Tag } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import Badge from '../components/common/Badge';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import ProductGallery from '../components/products/ProductGallery';
import BulkPricingTable from '../components/products/BulkPricingTable';
import QuantitySelector from '../components/products/QuantitySelector';
import ProductInformation from '../components/products/ProductInformation';
import RelatedProducts from '../components/products/RelatedProducts';
import WishlistButton from '../components/wishlist/WishlistButton';
import { ROUTES } from '../constants/routes';
import { useCart } from '../hooks/useCart';
import { getProductBySlug, getRelatedProducts, previewWholesalePrice } from '../services/productService';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../utils/currencyFormatter';
import { calculateWholesaleEstimate } from '../utils/priceCalculator';
import { validateWholesaleQuantity } from '../utils/quantityValidator';
import { recordRecentlyViewedSlug } from '../utils/recentlyViewed';

export default function ProductDetails() {
  const { slug } = useParams();
  const { addItem, isPersistentDbCart } = useCart();

  const [product, setProduct] = useState(null);
  const [related, setRelated] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [notFound, setNotFound] = useState(false);

  const [quantity, setQuantity] = useState(1);
  const [serverPreview, setServerPreview] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const loadProduct = useCallback(
    async (signal) => {
      setLoading(true);
      setError(null);
      setNotFound(false);
      try {
        const detail = await getProductBySlug(slug, signal);
        setProduct(detail);
        setQuantity(Number(detail?.minimumOrderQuantity || 1));
        recordRecentlyViewedSlug(slug);

        const rel = await getRelatedProducts(slug, 4, signal);
        setRelated(rel || []);
      } catch (err) {
        if (err?.isCanceled) return;
        if (err?.status === 404) {
          setNotFound(true);
        } else {
          setError(err?.message || 'Unable to load product details.');
        }
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [slug]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadProduct(controller.signal);
    window.scrollTo({ top: 0, behavior: 'smooth' });
    return () => controller.abort();
  }, [loadProduct]);

  const estimate = useMemo(() => {
    if (!product) return null;
    return calculateWholesaleEstimate({
      quantity,
      basePrice: product.basePrice,
      bulkPricingTiers: product.bulkPricingTiers,
    });
  }, [product, quantity]);

  const validation = useMemo(() => {
    if (!product) return { valid: false, message: '' };
    return validateWholesaleQuantity({
      quantity,
      minimumOrderQuantity: product.minimumOrderQuantity,
      quantityIncrement: product.quantityIncrement,
      availableStock: product.availableStock,
    });
  }, [product, quantity]);

  useEffect(() => {
    if (!product?.id || !validation.valid) {
      setServerPreview(null);
      return;
    }
    const controller = new AbortController();
    const timer = setTimeout(async () => {
      try {
        const res = await previewWholesalePrice(
          product.id,
          { quantity: Number(quantity), unit: product.baseUnit },
          controller.signal
        );
        setServerPreview(res);
      } catch {
        // Silently keep local estimate if preview request aborts or is temporarily offline
      }
    }, 220);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [product?.id, product?.baseUnit, quantity, validation.valid]);

  const handleAddToCartPreview = async () => {
    if (!product || !validation.valid) return;
    const res = await addItem(product, quantity);
    setFeedback({
      type: res?.ok ? 'success' : 'error',
      message: res?.message || '',
    });
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        {loading ? (
          <LoadingSkeleton variant="detail" />
        ) : notFound ? (
          <div className="rounded-2xl border border-gray-200 bg-white p-10 text-center">
            <h1 className="font-display text-2xl font-bold text-dark">
              Wholesale Vegetable Not Found
            </h1>
            <p className="mt-2 text-sm text-muted">
              This vegetable listing does not exist or is not currently active in our public catalogue.
            </p>
            <Link
              to={ROUTES.PRODUCTS}
              className="mt-5 inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              Browse All Vegetables
            </Link>
          </div>
        ) : error ? (
          <ErrorState title="Could not load vegetable details" message={error} onRetry={() => loadProduct()} />
        ) : product ? (
          <>
            <Breadcrumb
              items={[
                { label: 'Vegetables', to: ROUTES.PRODUCTS },
                { label: product.categoryName, to: `${ROUTES.CATEGORIES}/${product.categorySlug}` },
                { label: product.name },
              ]}
            />

            <div className="grid grid-cols-1 gap-8 lg:grid-cols-12">
              {/* Left Gallery */}
              <div className="lg:col-span-5">
                <ProductGallery images={product.images} productName={product.name} />
              </div>

              {/* Right Purchase Preview Column */}
              <div className="space-y-6 lg:col-span-7">
                <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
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
                    <Badge variant={product.inStock ? 'green' : 'red'}>
                      <PackageCheck className="h-3 w-3" aria-hidden="true" />
                      {product.inStock
                        ? `${formatQuantity(product.availableStock, product.baseUnit)} Available`
                        : 'Out of Stock'}
                    </Badge>
                  </div>

                  <h1 className="mt-3 font-display text-3xl font-bold text-dark">{product.name}</h1>
                  <p className="mt-1 text-xs text-muted">
                    SKU: <span className="font-semibold text-dark">{product.sku}</span> · Supplier:{' '}
                    <span className="font-semibold text-dark">{product.supplierName}</span>
                  </p>

                  {product.shortDescription && (
                    <p className="mt-3 text-sm text-gray-700">{product.shortDescription}</p>
                  )}

                  {/* Pricing Overview */}
                  <div className="mt-5 rounded-2xl bg-mint-bg/80 p-4">
                    <div className="flex flex-wrap items-baseline justify-between gap-2">
                      <div>
                        <span className="text-xs font-semibold uppercase tracking-wider text-primary">
                          {serverPreview?.priceSourceLabel || product.priceSourceLabel || 'Arun Wholesale Mandi price'}
                        </span>
                        <div className="mt-0.5 flex items-baseline gap-2">
                          <span className="font-display text-3xl font-bold text-primary">
                            {formatCurrency(serverPreview?.appliedUnitPrice ?? estimate?.applicableUnitPrice ?? product.basePrice)}
                          </span>
                          <span className="text-sm font-medium text-muted">
                            / {formatUnitLabel(product.baseUnit)}
                          </span>
                        </div>
                      </div>

                      {(serverPreview?.appliedTierMinimumQuantity || estimate?.applicableTier) && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-900">
                          <Tag className="h-3.5 w-3.5" aria-hidden="true" />
                          Bulk tier applied (Base: {formatCurrency(product.basePrice)})
                        </span>
                      )}
                    </div>
                  </div>

                  {/* Quantity Selector & Estimated Subtotal */}
                  <div className="mt-6 space-y-4">
                    <div>
                      <span className="mb-2 block text-sm font-semibold text-dark">
                        Select Wholesale Quantity
                      </span>
                      <QuantitySelector
                        value={quantity}
                        min={product.minimumOrderQuantity}
                        step={product.quantityIncrement}
                        max={product.availableStock}
                        unit={product.baseUnit}
                        disabled={!product.inStock}
                        onChange={setQuantity}
                      />
                    </div>

                    {validation.valid && (serverPreview || estimate) && (
                      <div className="rounded-xl border border-emerald-200 bg-surface p-4 text-sm">
                        <div className="flex items-center justify-between">
                          <span className="text-muted">Estimated wholesale subtotal</span>
                          <span className="font-display text-xl font-bold text-primary">
                            {formatCurrency(serverPreview?.totalPrice ?? estimate.estimatedSubtotal)}
                          </span>
                        </div>
                        {(serverPreview?.savings ?? estimate?.estimatedSavings ?? 0) > 0 && (
                          <div className="mt-1 flex items-center justify-between text-xs font-semibold text-emerald-700">
                            <span>Bulk tier savings vs. base catalogue price</span>
                            <span>{formatCurrency(serverPreview?.savings ?? estimate.estimatedSavings)}</span>
                          </div>
                        )}
                        <p className="mt-1.5 text-[11px] text-muted">
                          {isPersistentDbCart
                            ? 'Live wholesale pricing calculated on the server. Final delivery & tax verified at checkout.'
                            : 'Backend-calculated wholesale preview — sign in as a customer to save cart & place Cash on Delivery orders.'}
                        </p>
                      </div>
                    )}

                    {feedback && (
                      <div
                        role="status"
                        className={`flex items-center gap-2 rounded-xl px-4 py-3 text-sm font-medium ${
                          feedback.type === 'error'
                            ? 'bg-red-50 text-danger'
                            : 'bg-emerald-50 text-primary-dark'
                        }`}
                      >
                        <CheckCircle2 className="h-4 w-4 shrink-0" aria-hidden="true" />
                        <span>{feedback.message}</span>
                        {feedback.type === 'success' && (
                          <Link to={ROUTES.CART} className="ml-auto font-bold underline">
                            {isPersistentDbCart ? 'View Wholesale Cart' : 'View Cart Preview'}
                          </Link>
                        )}
                      </div>
                    )}

                    <div className="flex flex-wrap items-center gap-3 pt-1">
                      <button
                        type="button"
                        onClick={handleAddToCartPreview}
                        disabled={!product.inStock || !validation.valid}
                        className="inline-flex flex-1 items-center justify-center gap-2 rounded-xl bg-primary px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-primary-dark disabled:cursor-not-allowed disabled:bg-gray-300"
                      >
                        <ShoppingCart className="h-4 w-4" aria-hidden="true" />
                        {isPersistentDbCart ? 'Add to Wholesale Cart' : 'Add to Cart Preview'}
                      </button>

                      <WishlistButton
                        product={product}
                        variant="button"
                        onFeedback={setFeedback}
                      />

                      <Link
                        to={ROUTES.PRODUCTS}
                        className="inline-flex items-center justify-center rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-semibold text-dark transition hover:border-primary hover:text-primary"
                      >
                        Continue Shopping
                      </Link>
                    </div>
                  </div>
                </div>

                <BulkPricingTable
                  tiers={product.bulkPricingTiers}
                  basePrice={product.basePrice}
                  selectedQuantity={quantity}
                  unit={product.baseUnit}
                  priceSourceLabel={product.priceSourceLabel}
                />
              </div>
            </div>

            <div className="mt-8">
              <ProductInformation product={product} />
            </div>

            <RelatedProducts products={related} onFeedback={setFeedback} />
          </>
        ) : null}
      </div>
  );
}
