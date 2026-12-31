import { useCallback, useEffect, useMemo, useState } from 'react';
import { Info, LineChart as LineChartIcon, Search } from 'lucide-react';
import Breadcrumb from '../components/common/Breadcrumb';
import LoadingSkeleton from '../components/common/LoadingSkeleton';
import ErrorState from '../components/common/ErrorState';
import EmptyState from '../components/common/EmptyState';
import MarketPriceTable from '../components/market/MarketPriceTable';
import PriceTrendChart from '../components/market/PriceTrendChart';
import { useCategories } from '../hooks/useCategories';
import { useDebounce } from '../hooks/useDebounce';
import { getProductPriceHistory, getTodayPrices } from '../services/marketPriceService';

export default function MarketPrices() {
  const { categories } = useCategories();

  const [query, setQuery] = useState('');
  const [categorySlug, setCategorySlug] = useState('');
  const [sort, setSort] = useState('name,asc');
  const debouncedQuery = useDebounce(query, 280);

  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [selectedItem, setSelectedItem] = useState(null);
  const [days, setDays] = useState(30);
  const [history, setHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  const loadPrices = useCallback(
    async (signal) => {
      setLoading(true);
      setError(null);
      try {
        const res = await getTodayPrices(
          {
            q: debouncedQuery.trim() || undefined,
            category: categorySlug || undefined,
            sort,
          },
          signal
        );
        setItems(res);
        setSelectedItem((current) => {
          if (current && res.some((item) => item.slug === current.slug)) {
            return res.find((item) => item.slug === current.slug);
          }
          return res[0] || null;
        });
      } catch (err) {
        if (!err?.isCanceled) {
          setError(err?.message || 'Unable to load FreshBulk catalogue prices.');
        }
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [categorySlug, debouncedQuery, sort]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadPrices(controller.signal);
    return () => controller.abort();
  }, [loadPrices]);

  useEffect(() => {
    if (!selectedItem?.slug) {
      setHistory([]);
      return undefined;
    }
    const controller = new AbortController();
    setHistoryLoading(true);
    getProductPriceHistory(selectedItem.slug, days, controller.signal)
      .then((res) => setHistory(res || []))
      .catch((err) => {
        if (!err?.isCanceled) {
          setHistory([]);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setHistoryLoading(false);
        }
      });
    return () => controller.abort();
  }, [days, selectedItem?.slug]);

  const latestTimestamp = useMemo(() => {
    const timestamps = items
      .map((i) => i.lastUpdatedAt)
      .filter(Boolean)
      .map((iso) => Date.parse(iso))
      .filter((ms) => !Number.isNaN(ms));
    if (timestamps.length === 0) return null;
    return new Date(Math.max(...timestamps)).toLocaleString('en-IN');
  }, [items]);

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: 'Market Prices' }]} />

      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-gray-200 pb-6">
        <div>
          <h1 className="font-display text-3xl font-bold text-dark">
            FreshBulk Catalogue Prices &amp; Trends
          </h1>
          <p className="mt-1 text-sm text-muted">
            Current FreshBulk wholesale catalogue prices and recorded historical adjustments.
          </p>
        </div>

        {latestTimestamp && (
          <div className="rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2 text-xs text-primary-dark">
            <span className="font-semibold">Latest catalogue update:</span> {latestTimestamp}
          </div>
        )}
      </div>

      {/* Explicit Data-Source Disclosure */}
      <div className="mt-6 flex items-start gap-3 rounded-2xl border border-amber-200 bg-amber-50/70 p-4 text-xs leading-relaxed text-amber-950">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" aria-hidden="true" />
        <div>
          <span className="font-bold">Data Source Notice:</span> Prices shown below reflect{' '}
          <strong>FreshBulk internal catalogue demonstration rates</strong> stored in{' '}
          <code>freshbulk_db</code>. External APMC / government mandi feeds are not integrated yet
          and will be added in a future phase.
        </div>
      </div>

      {/* Filter Bar */}
      <div className="mt-6 grid grid-cols-1 gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs sm:grid-cols-4">
        <div className="relative sm:col-span-2">
          <Search
            className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted"
            aria-hidden="true"
          />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Filter by vegetable name or SKU..."
            aria-label="Filter catalogue prices"
            className="h-10 w-full rounded-xl border border-gray-200 bg-surface pl-9 pr-3 text-sm text-dark focus:border-primary focus:bg-white focus:outline-none"
          />
        </div>

        <select
          aria-label="Filter by category"
          value={categorySlug}
          onChange={(e) => setCategorySlug(e.target.value)}
          className="h-10 rounded-xl border border-gray-200 bg-white px-3 text-sm text-dark focus:border-primary focus:outline-none"
        >
          <option value="">All Categories</option>
          {categories.map((cat) => (
            <option key={cat.slug} value={cat.slug}>
              {cat.name}
            </option>
          ))}
        </select>

        <select
          aria-label="Sort prices"
          value={sort}
          onChange={(e) => setSort(e.target.value)}
          className="h-10 rounded-xl border border-gray-200 bg-white px-3 text-sm text-dark focus:border-primary focus:outline-none"
        >
          <option value="name,asc">Name: A to Z</option>
          <option value="name,desc">Name: Z to A</option>
          <option value="price,asc">Price: Low to High</option>
          <option value="price,desc">Price: High to Low</option>
        </select>
      </div>

      {/* Price Table & Historical Chart */}
      <div className="mt-6 space-y-6">
        {loading ? (
          <LoadingSkeleton variant="table" count={6} />
        ) : error ? (
          <ErrorState title="Could not load catalogue prices" message={error} onRetry={() => loadPrices()} />
        ) : items.length === 0 ? (
          <EmptyState
            icon={LineChartIcon}
            title="No catalogue prices matched your filter"
            description="Try clearing the search query or selecting another category."
          />
        ) : (
          <>
            <MarketPriceTable
              items={items}
              selectedSlug={selectedItem?.slug}
              onSelectProduct={setSelectedItem}
            />

            <PriceTrendChart
              product={selectedItem}
              history={history}
              days={days}
              onDaysChange={setDays}
              loading={historyLoading}
            />
          </>
        )}
      </div>
    </div>
  );
}
