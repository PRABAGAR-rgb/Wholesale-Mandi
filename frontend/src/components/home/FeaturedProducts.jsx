import { Link } from 'react-router-dom';
import { ArrowRight, Sprout } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import ProductGrid from '../products/ProductGrid';
import LoadingSkeleton from '../common/LoadingSkeleton';
import ErrorState from '../common/ErrorState';
import EmptyState from '../common/EmptyState';

export default function FeaturedProducts({ products = [], loading, error, onRetry, onFeedback }) {
  return (
    <section className="border-y border-gray-100 bg-white py-12" aria-labelledby="featured-heading">
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <span className="text-xs font-bold uppercase tracking-wider text-primary">
              Catalogue Highlights
            </span>
            <h2 id="featured-heading" className="mt-1 font-display text-2xl font-bold text-dark sm:text-3xl">
              Featured Vegetables
            </h2>
            <p className="mt-1 text-sm text-muted">
              Active listings from approved wholesale suppliers with configured catalogue rates.
            </p>
          </div>

          <Link
            to={ROUTES.PRODUCTS}
            className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2 text-sm font-semibold text-primary transition hover:bg-emerald-100"
          >
            Browse Full Catalogue
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </Link>
        </div>

        <div className="mt-7">
          {loading ? (
            <LoadingSkeleton count={4} />
          ) : error ? (
            <ErrorState title="Could not load featured vegetables" message={error} onRetry={onRetry} />
          ) : products.length === 0 ? (
            <EmptyState
              icon={Sprout}
              title="No featured vegetables listed yet"
              description="Active featured produce from approved suppliers will appear here."
            />
          ) : (
            <ProductGrid products={products} onFeedback={onFeedback} />
          )}
        </div>
      </div>
    </section>
  );
}
