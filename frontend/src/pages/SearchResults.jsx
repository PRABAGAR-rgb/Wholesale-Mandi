import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { SearchX } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import EmptyState from '../components/common/EmptyState';
import Pagination from '../components/common/Pagination';
import ProductSearch from '../components/products/ProductSearch';
import ProductSort from '../components/products/ProductSort';
import ProductGrid from '../components/products/ProductGrid';
import CategoryCard from '../components/categories/CategoryCard';
import { ROUTES } from '../constants/routes';
import { useProducts } from '../hooks/useProducts';
import { getSearchSuggestions } from '../services/productService';

export default function SearchResults() {
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get('q') || '';
  const page = Math.max(0, Number.parseInt(searchParams.get('page') || '0', 10) || 0);
  const sort = searchParams.get('sort') || 'relevance';

  const [matchingCategories, setMatchingCategories] = useState([]);

  useEffect(() => {
    if (!query.trim()) {
      setMatchingCategories([]);
      return undefined;
    }
    const controller = new AbortController();
    getSearchSuggestions(query.trim(), 4, controller.signal)
      .then((res) => setMatchingCategories(res?.categories || []))
      .catch(() => {});
    return () => controller.abort();
  }, [query]);

  const params = useMemo(
    () => ({
      q: query.trim() || undefined,
      page,
      size: 12,
      sort,
    }),
    [page, query, sort]
  );

  const { content: products, totalElements, totalPages, loading, error, reload } = useProducts(params);

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <Breadcrumb items={[{ label: 'Search' }]} />

        <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
          <h1 className="font-display text-2xl font-bold text-dark">
            {query.trim() ? `Search Results for "${query.trim()}"` : 'Search Wholesale Vegetables'}
          </h1>
          <div className="mt-4 max-w-2xl">
            <ProductSearch initialQuery={query} />
          </div>
        </div>

        {matchingCategories.length > 0 && (
          <section className="mt-8">
            <h2 className="mb-4 font-display text-lg font-bold text-dark">Matching Categories</h2>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {matchingCategories.map((cat) => (
                <CategoryCard key={cat.id || cat.slug} category={cat} />
              ))}
            </div>
          </section>
        )}

        <div className="mt-8">
          <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
            <p className="text-sm text-muted">
              <span className="font-bold text-dark">{totalElements}</span> vegetables matched
            </p>
            <ProductSort
              value={sort}
              onChange={(nextSort) => {
                const next = new URLSearchParams(searchParams);
                next.set('sort', nextSort);
                next.set('page', '0');
                setSearchParams(next);
              }}
            />
          </div>

          {loading ? (
            <LoadingSkeleton count={4} />
          ) : error ? (
            <ErrorState title="Search unavailable" message={error} onRetry={reload} />
          ) : products.length === 0 ? (
            <EmptyState
              icon={SearchX}
              title="No vegetables found. Try another search or browse our categories."
              description="Check spelling or search by category such as tomato, onion, spinach, or root vegetables."
              action={
                <Link
                  to={ROUTES.CATEGORIES}
                  className="inline-flex items-center rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-primary-dark"
                >
                  Browse Categories
                </Link>
              }
            />
          ) : (
            <ProductGrid products={products} />
          )}

          <Pagination
            page={page}
            totalPages={totalPages}
            totalElements={totalElements}
            onPageChange={(nextPage) => {
              const next = new URLSearchParams(searchParams);
              next.set('page', String(nextPage));
              setSearchParams(next);
            }}
          />
        </div>
    </div>
  );
}
