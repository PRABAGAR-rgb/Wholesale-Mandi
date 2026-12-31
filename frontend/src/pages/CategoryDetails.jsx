import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { ArrowLeft, Sprout } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import EmptyState from '../components/common/EmptyState';
import Pagination from '../components/common/Pagination';
import ProductSort from '../components/products/ProductSort';
import ProductFilters from '../components/products/ProductFilters';
import ProductGrid from '../components/products/ProductGrid';
import { ROUTES } from '../constants/routes';
import { getCategoryBySlug } from '../services/categoryService';
import { useProducts } from '../hooks/useProducts';

export default function CategoryDetails() {
  const { slug } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();

  const [category, setCategory] = useState(null);
  const [catLoading, setCatLoading] = useState(true);
  const [catError, setCatError] = useState(null);
  const [notFound, setNotFound] = useState(false);

  const loadCategory = useCallback(
    async (signal) => {
      setCatLoading(true);
      setCatError(null);
      setNotFound(false);
      try {
        const data = await getCategoryBySlug(slug, signal);
        setCategory(data);
      } catch (err) {
        if (err?.isCanceled) return;
        if (err?.status === 404) {
          setNotFound(true);
        } else {
          setCatError(err?.message || 'Unable to load category.');
        }
      } finally {
        if (!signal?.aborted) {
          setCatLoading(false);
        }
      }
    },
    [slug]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadCategory(controller.signal);
    return () => controller.abort();
  }, [loadCategory]);

  const filters = useMemo(
    () => ({
      category: slug,
      minPrice: searchParams.get('minPrice') || '',
      maxPrice: searchParams.get('maxPrice') || '',
      grade: searchParams.get('grade') || '',
      unit: searchParams.get('unit') || '',
      maxMinOrderQty: searchParams.get('maxMinOrderQty') || '',
      availableOnly: searchParams.get('availableOnly') === 'true',
      organicOnly: searchParams.get('organicOnly') === 'true',
    }),
    [searchParams, slug]
  );

  const page = Math.max(0, Number.parseInt(searchParams.get('page') || '0', 10) || 0);
  const sort = searchParams.get('sort') || 'relevance';

  const queryParams = useMemo(
    () => ({
      page,
      size: 12,
      sort,
      category: notFound ? undefined : slug,
      minPrice: filters.minPrice || undefined,
      maxPrice: filters.maxPrice || undefined,
      grade: filters.grade || undefined,
      unit: filters.unit || undefined,
      maxMinOrderQty: filters.maxMinOrderQty || undefined,
      availableOnly: filters.availableOnly ? 'true' : undefined,
      organicOnly: filters.organicOnly ? 'true' : undefined,
    }),
    [filters, notFound, page, slug, sort]
  );

  const { content: products, totalElements, totalPages, loading, error, reload } = useProducts(queryParams);

  const applyFilterUpdates = (nextFilters) => {
    const next = new URLSearchParams();
    if (nextFilters.minPrice) next.set('minPrice', nextFilters.minPrice);
    if (nextFilters.maxPrice) next.set('maxPrice', nextFilters.maxPrice);
    if (nextFilters.grade) next.set('grade', nextFilters.grade);
    if (nextFilters.unit) next.set('unit', nextFilters.unit);
    if (nextFilters.maxMinOrderQty) next.set('maxMinOrderQty', nextFilters.maxMinOrderQty);
    if (nextFilters.availableOnly) next.set('availableOnly', 'true');
    if (nextFilters.organicOnly) next.set('organicOnly', 'true');
    if (sort !== 'relevance') next.set('sort', sort);
    next.set('page', '0');
    setSearchParams(next);
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        {catLoading ? (
          <LoadingSkeleton count={4} />
        ) : notFound ? (
          <div className="rounded-2xl border border-gray-200 bg-white p-10 text-center">
            <h1 className="font-display text-2xl font-bold text-dark">Category Not Found</h1>
            <p className="mt-2 text-sm text-muted">
              The requested vegetable category does not exist or is inactive.
            </p>
            <Link
              to={ROUTES.CATEGORIES}
              className="mt-5 inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              Browse All Categories
            </Link>
          </div>
        ) : catError ? (
          <ErrorState title="Unable to load category" message={catError} onRetry={() => loadCategory()} />
        ) : category ? (
          <>
            <Breadcrumb
              items={[
                { label: 'Categories', to: ROUTES.CATEGORIES },
                { label: category.name },
              ]}
            />

            <div className="rounded-2xl border border-emerald-200 bg-mint-bg/60 p-6 sm:p-8">
              <h1 className="font-display text-3xl font-bold text-dark">{category.name}</h1>
              {category.description && (
                <p className="mt-2 max-w-2xl text-sm text-gray-700">{category.description}</p>
              )}
              <p className="mt-3 text-xs font-semibold text-primary">
                {category.productCount ?? totalElements} active wholesale listings
              </p>

              {(category.subcategories || []).length > 0 && (
                <div className="mt-4 flex flex-wrap gap-2">
                  {category.subcategories.map((sub) => (
                    <Link
                      key={sub.slug}
                      to={`${ROUTES.CATEGORIES}/${sub.slug}`}
                      className="rounded-full border border-emerald-200 bg-white px-3.5 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-50"
                    >
                      {sub.name} ({sub.productCount})
                    </Link>
                  ))}
                </div>
              )}
            </div>

            <div className="mt-8 grid grid-cols-1 gap-8 lg:grid-cols-12">
              <aside className="lg:col-span-3">
                <ProductFilters
                  hideCategoryFilter
                  filters={filters}
                  onApply={applyFilterUpdates}
                  onClear={() => setSearchParams({})}
                />
              </aside>

              <div className="lg:col-span-9">
                <div className="mb-6 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-200 bg-white px-4 py-3">
                  <p className="text-sm text-muted">
                    <span className="font-bold text-dark">{totalElements}</span> vegetables in {category.name}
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
                  <ErrorState title="Could not load category products" message={error} onRetry={reload} />
                ) : products.length === 0 ? (
                  <EmptyState
                    icon={Sprout}
                    title="No vegetables match these filters"
                    description="Reset category filters or browse another vegetable category."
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
          </>
        ) : null}
    </div>
  );
}
