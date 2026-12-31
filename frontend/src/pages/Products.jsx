import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { LayoutGrid, List, SlidersHorizontal, Sprout, X } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import Modal from '../components/common/Modal';
import Pagination from '../components/common/Pagination';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import EmptyState from '../components/common/EmptyState';
import ProductFilters from '../components/products/ProductFilters';
import ProductSort from '../components/products/ProductSort';
import ProductGrid from '../components/products/ProductGrid';
import ProductList from '../components/products/ProductList';
import ProductSearch from '../components/products/ProductSearch';
import { useCategories } from '../hooks/useCategories';
import { useProducts } from '../hooks/useProducts';

export default function Products() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [viewMode, setViewMode] = useState('grid');
  const [mobileFilterOpen, setMobileFilterOpen] = useState(false);
  const [toast, setToast] = useState(null);

  const { categories } = useCategories();

  const filters = useMemo(
    () => ({
      q: searchParams.get('q') || '',
      category: searchParams.get('category') || '',
      minPrice: searchParams.get('minPrice') || '',
      maxPrice: searchParams.get('maxPrice') || '',
      grade: searchParams.get('grade') || '',
      unit: searchParams.get('unit') || '',
      supplierId: searchParams.get('supplierId') || '',
      maxMinOrderQty: searchParams.get('maxMinOrderQty') || '',
      availableOnly: searchParams.get('availableOnly') === 'true',
      organicOnly: searchParams.get('organicOnly') === 'true',
    }),
    [searchParams]
  );

  const page = Math.max(0, Number.parseInt(searchParams.get('page') || '0', 10) || 0);
  const sort = searchParams.get('sort') || 'relevance';

  const queryParams = useMemo(
    () => ({
      page,
      size: 12,
      sort,
      q: filters.q || undefined,
      category: filters.category || undefined,
      minPrice: filters.minPrice || undefined,
      maxPrice: filters.maxPrice || undefined,
      grade: filters.grade || undefined,
      unit: filters.unit || undefined,
      supplierId: filters.supplierId || undefined,
      maxMinOrderQty: filters.maxMinOrderQty || undefined,
      availableOnly: filters.availableOnly ? 'true' : undefined,
      organicOnly: filters.organicOnly ? 'true' : undefined,
    }),
    [filters, page, sort]
  );

  const { content: products, totalElements, totalPages, loading, error, reload } = useProducts(queryParams);

  const supplierOptions = useMemo(() => {
    const map = new Map();
    for (const p of products) {
      if (p.supplierId && p.supplierName) {
        map.set(p.supplierId, p.supplierName);
      }
    }
    return Array.from(map.entries()).map(([id, name]) => ({ id, name }));
  }, [products]);

  const applyFilterUpdates = (nextFilters) => {
    const next = new URLSearchParams();
    const merged = { ...filters, ...nextFilters };
    if (merged.q) next.set('q', merged.q);
    if (merged.category) next.set('category', merged.category);
    if (merged.minPrice) next.set('minPrice', merged.minPrice);
    if (merged.maxPrice) next.set('maxPrice', merged.maxPrice);
    if (merged.grade) next.set('grade', merged.grade);
    if (merged.unit) next.set('unit', merged.unit);
    if (merged.supplierId) next.set('supplierId', merged.supplierId);
    if (merged.maxMinOrderQty) next.set('maxMinOrderQty', merged.maxMinOrderQty);
    if (merged.availableOnly) next.set('availableOnly', 'true');
    if (merged.organicOnly) next.set('organicOnly', 'true');
    if (sort && sort !== 'relevance') next.set('sort', sort);
    next.set('page', '0');
    setSearchParams(next);
    setMobileFilterOpen(false);
  };

  const clearAllFilters = () => {
    setSearchParams({});
    setMobileFilterOpen(false);
  };

  const handleSortChange = (nextSort) => {
    const next = new URLSearchParams(searchParams);
    next.set('sort', nextSort);
    next.set('page', '0');
    setSearchParams(next);
  };

  const handlePageChange = (nextPage) => {
    const next = new URLSearchParams(searchParams);
    next.set('page', String(nextPage));
    setSearchParams(next);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const activeChips = useMemo(() => {
    const chips = [];
    if (filters.q) chips.push({ key: 'q', label: `Search: "${filters.q}"` });
    if (filters.category) chips.push({ key: 'category', label: `Category: ${filters.category}` });
    if (filters.minPrice) chips.push({ key: 'minPrice', label: `Min ₹${filters.minPrice}` });
    if (filters.maxPrice) chips.push({ key: 'maxPrice', label: `Max ₹${filters.maxPrice}` });
    if (filters.grade) chips.push({ key: 'grade', label: filters.grade.replace('_', ' ') });
    if (filters.unit) chips.push({ key: 'unit', label: `Unit: ${filters.unit}` });
    if (filters.maxMinOrderQty) chips.push({ key: 'maxMinOrderQty', label: `Max MOQ: ${filters.maxMinOrderQty}` });
    if (filters.availableOnly) chips.push({ key: 'availableOnly', label: 'In stock only' });
    if (filters.organicOnly) chips.push({ key: 'organicOnly', label: 'Organic only' });
    return chips;
  }, [filters]);

  const removeChip = (key) => {
    const updated = { ...filters, [key]: key.endsWith('Only') ? false : '' };
    applyFilterUpdates(updated);
  };

  const showFeedback = (fb) => {
    setToast(fb);
    setTimeout(() => setToast(null), 3000);
  };

  return (
    <>
      {toast && (
        <div
          role="status"
          className={`fixed bottom-20 right-4 z-50 rounded-xl px-4 py-3 text-sm font-semibold shadow-lg md:bottom-6 ${
            toast.type === 'error' ? 'bg-danger text-white' : 'bg-primary text-white'
          }`}
        >
          {toast.message}
        </div>
      )}

      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <Breadcrumb items={[{ label: 'Vegetables' }]} />

        <div className="flex flex-col gap-4 border-b border-gray-200 pb-6 md:flex-row md:items-end md:justify-between">
          <div>
            <h1 className="font-display text-3xl font-bold text-dark">
              Wholesale Vegetable Catalogue
            </h1>
            <p className="mt-1 text-sm text-muted">
              Browse active wholesale produce with bulk slab tiers and minimum order details.
            </p>
          </div>
          <div className="w-full md:hidden">
            <ProductSearch initialQuery={filters.q} />
          </div>
        </div>

        <div className="mt-8 grid grid-cols-1 gap-8 lg:grid-cols-12">
          {/* Desktop Left Filter Panel */}
          <aside className="hidden lg:col-span-3 lg:block">
            <ProductFilters
              filters={filters}
              categories={categories}
              suppliers={supplierOptions}
              onApply={applyFilterUpdates}
              onClear={clearAllFilters}
            />
          </aside>

          {/* Main Results Column */}
          <div className="lg:col-span-9">
            {/* Toolbar */}
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white px-4 py-3 shadow-xs">
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => setMobileFilterOpen(true)}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-surface px-3 py-2 text-xs font-semibold text-dark lg:hidden"
                >
                  <SlidersHorizontal className="h-4 w-4 text-primary" aria-hidden="true" />
                  Filters {activeChips.length > 0 ? `(${activeChips.length})` : ''}
                </button>
                <p className="text-sm text-muted">
                  <span className="font-bold text-dark">{totalElements}</span> wholesale items found
                </p>
              </div>

              <div className="flex items-center gap-3">
                <ProductSort value={sort} onChange={handleSortChange} />

                <div className="hidden items-center rounded-xl border border-gray-200 bg-surface p-1 sm:inline-flex">
                  <button
                    type="button"
                    onClick={() => setViewMode('grid')}
                    aria-label="Grid view"
                    aria-pressed={viewMode === 'grid'}
                    className={`rounded-lg p-1.5 transition ${
                      viewMode === 'grid' ? 'bg-white text-primary shadow-xs' : 'text-muted'
                    }`}
                  >
                    <LayoutGrid className="h-4 w-4" aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    onClick={() => setViewMode('list')}
                    aria-label="List view"
                    aria-pressed={viewMode === 'list'}
                    className={`rounded-lg p-1.5 transition ${
                      viewMode === 'list' ? 'bg-white text-primary shadow-xs' : 'text-muted'
                    }`}
                  >
                    <List className="h-4 w-4" aria-hidden="true" />
                  </button>
                </div>
              </div>
            </div>

            {/* Active Filter Chips */}
            {activeChips.length > 0 && (
              <div className="mt-4 flex flex-wrap items-center gap-2">
                {activeChips.map((chip) => (
                  <button
                    key={chip.key}
                    type="button"
                    onClick={() => removeChip(chip.key)}
                    className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-mint-bg px-3 py-1 text-xs font-semibold text-primary hover:bg-emerald-100"
                  >
                    {chip.label}
                    <X className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                ))}
                <button
                  type="button"
                  onClick={clearAllFilters}
                  className="text-xs font-semibold text-muted underline hover:text-dark"
                >
                  Reset all
                </button>
              </div>
            )}

            {/* Product Results */}
            <div className="mt-6">
              {loading ? (
                <LoadingSkeleton count={8} />
              ) : error ? (
                <ErrorState title="Could not load catalogue" message={error} onRetry={reload} />
              ) : products.length === 0 ? (
                <EmptyState
                  icon={Sprout}
                  title="No matching wholesale vegetables found"
                  description="Try adjusting your price range, grade, category, or search term."
                  action={
                    <button
                      type="button"
                      onClick={clearAllFilters}
                      className="rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-primary-dark"
                    >
                      Clear All Filters
                    </button>
                  }
                />
              ) : viewMode === 'list' ? (
                <ProductList products={products} onFeedback={showFeedback} />
              ) : (
                <ProductGrid products={products} onFeedback={showFeedback} />
              )}

              <Pagination
                page={page}
                totalPages={totalPages}
                totalElements={totalElements}
                onPageChange={handlePageChange}
              />
            </div>
          </div>
        </div>
      </div>

      {/* Mobile Filters Modal */}
      <Modal
        isOpen={mobileFilterOpen}
        onClose={() => setMobileFilterOpen(false)}
        title="Filter Wholesale Vegetables"
      >
        <ProductFilters
          filters={filters}
          categories={categories}
          suppliers={supplierOptions}
          onApply={applyFilterUpdates}
          onClear={clearAllFilters}
        />
      </Modal>
    </>
  );
}
