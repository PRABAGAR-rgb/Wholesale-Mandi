import { Link } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import CategoryCard from '../categories/CategoryCard';
import LoadingSkeleton from '../common/LoadingSkeleton';
import ErrorState from '../common/ErrorState';

export default function CategorySection({ categories = [], loading, error, onRetry }) {
  return (
    <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8" aria-labelledby="categories-heading">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <span className="text-xs font-bold uppercase tracking-wider text-primary">
            Wholesale Aisles
          </span>
          <h2 id="categories-heading" className="mt-1 font-display text-2xl font-bold text-dark sm:text-3xl">
            Shop by Category
          </h2>
        </div>
        <Link
          to={ROUTES.CATEGORIES}
          className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline"
        >
          View all categories
          <ArrowRight className="h-4 w-4" aria-hidden="true" />
        </Link>
      </div>

      <div className="mt-7">
        {loading ? (
          <LoadingSkeleton count={4} />
        ) : error ? (
          <ErrorState title="Could not load categories" message={error} onRetry={onRetry} />
        ) : (
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {categories.slice(0, 6).map((category) => (
              <CategoryCard key={category.id || category.slug} category={category} />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
