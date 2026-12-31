import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Sprout } from 'lucide-react';
import HeroSection from '../components/home/HeroSection';
import CategorySection from '../components/home/CategorySection';
import FeaturedProducts from '../components/home/FeaturedProducts';
import WholesaleOffers from '../components/home/WholesaleOffers';
import BenefitsSection from '../components/home/BenefitsSection';
import HowItWorks from '../components/home/HowItWorks';
import BusinessCustomers from '../components/home/BusinessCustomers';
import ProductGrid from '../components/products/ProductGrid';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import { useCategories } from '../hooks/useCategories';
import { getFeaturedProducts, getProducts } from '../services/productService';
import { ROUTES } from '../constants/routes';

export default function Home() {
  const {
    categories,
    loading: catLoading,
    error: catError,
    reload: reloadCategories,
  } = useCategories();

  const [featured, setFeatured] = useState([]);
  const [featuredLoading, setFeaturedLoading] = useState(true);
  const [featuredError, setFeaturedError] = useState(null);

  const [seasonal, setSeasonal] = useState([]);
  const [seasonalLoading, setSeasonalLoading] = useState(true);
  const [seasonalError, setSeasonalError] = useState(null);

  const [toast, setToast] = useState(null);

  const showFeedback = useCallback((fb) => {
    setToast(fb);
    setTimeout(() => {
      setToast((current) => (current === fb ? null : current));
    }, 3200);
  }, []);

  const loadHomepageProducts = useCallback(async (signal) => {
    setFeaturedLoading(true);
    setFeaturedError(null);
    setSeasonalLoading(true);
    setSeasonalError(null);

    const [featResult, seasResult] = await Promise.allSettled([
      getFeaturedProducts(8, signal),
      getProducts({ category: 'seasonal-vegetables', size: 4, page: 0 }, signal),
    ]);

    if (signal?.aborted) return;

    if (featResult.status === 'fulfilled') {
      setFeatured(featResult.value || []);
    } else if (!featResult.reason?.isCanceled) {
      setFeaturedError(featResult.reason?.message || 'Unable to load featured vegetables.');
    }
    setFeaturedLoading(false);

    if (seasResult.status === 'fulfilled') {
      setSeasonal(seasResult.value?.content || []);
    } else if (!seasResult.reason?.isCanceled) {
      setSeasonalError(seasResult.reason?.message || 'Unable to load seasonal vegetables.');
    }
    setSeasonalLoading(false);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    loadHomepageProducts(controller.signal);
    return () => controller.abort();
  }, [loadHomepageProducts]);

  return (
    <>
      {toast && (
        <div
          role="status"
          className={`fixed bottom-20 right-4 z-50 rounded-xl px-4 py-3 text-sm font-semibold shadow-lg md:bottom-6 ${
            toast.type === 'error'
              ? 'bg-danger text-white'
              : 'bg-primary text-white'
          }`}
        >
          {toast.message}
        </div>
      )}

      <HeroSection />

      <CategorySection
        categories={categories}
        loading={catLoading}
        error={catError}
        onRetry={reloadCategories}
      />

      <FeaturedProducts
        products={featured}
        loading={featuredLoading}
        error={featuredError}
        onRetry={() => loadHomepageProducts()}
        onFeedback={showFeedback}
      />

      <WholesaleOffers products={featured} />

      <BenefitsSection />

      <HowItWorks />

      <BusinessCustomers />

      {/* Seasonal Vegetables Section */}
      <section className="border-t border-gray-100 bg-white py-12" aria-labelledby="seasonal-heading">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <span className="inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-primary">
                <Sprout className="h-3.5 w-3.5" aria-hidden="true" />
                Harvest Window
              </span>
              <h2 id="seasonal-heading" className="mt-1 font-display text-2xl font-bold text-dark sm:text-3xl">
                Seasonal Vegetables
              </h2>
            </div>

            <Link
              to={`${ROUTES.CATEGORIES}/seasonal-vegetables`}
              className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline"
            >
              View all seasonal produce
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          </div>

          <div className="mt-7">
            {seasonalLoading ? (
              <LoadingSkeleton count={4} />
            ) : seasonalError ? (
              <ErrorState
                title="Could not load seasonal vegetables"
                message={seasonalError}
                onRetry={() => loadHomepageProducts()}
              />
            ) : seasonal.length === 0 ? (
              <p className="rounded-2xl border border-dashed border-gray-200 bg-surface p-8 text-center text-sm text-muted">
                No seasonal vegetables are currently listed in the active catalogue.
              </p>
            ) : (
              <ProductGrid products={seasonal} onFeedback={showFeedback} />
            )}
          </div>
        </div>
      </section>
    </>
  );
}
