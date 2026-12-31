import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { FolderTree, Loader2, Search, X } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { useDebounce } from '../../hooks/useDebounce';
import { getSearchSuggestions } from '../../services/productService';
import { formatCurrency, formatUnitLabel } from '../../utils/currencyFormatter';

export default function ProductSearch({
  initialQuery = '',
  placeholder = 'Search tomatoes, onions, potatoes and more...',
  className = '',
  onNavigate,
}) {
  const [query, setQuery] = useState(initialQuery);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [suggestions, setSuggestions] = useState({ products: [], categories: [] });
  const [activeIndex, setActiveIndex] = useState(-1);

  const containerRef = useRef(null);
  const navigate = useNavigate();
  const debouncedQuery = useDebounce(query, 280);

  useEffect(() => {
    setQuery(initialQuery);
  }, [initialQuery]);

  useEffect(() => {
    const trimmed = debouncedQuery.trim();
    if (trimmed.length < 2) {
      setSuggestions({ products: [], categories: [] });
      setLoading(false);
      return undefined;
    }

    const controller = new AbortController();
    setLoading(true);
    getSearchSuggestions(trimmed, 6, controller.signal)
      .then((res) => {
        setSuggestions({
          products: res?.products || [],
          categories: res?.categories || [],
        });
        setActiveIndex(-1);
      })
      .catch((err) => {
        if (!err?.isCanceled) {
          setSuggestions({ products: [], categories: [] });
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [debouncedQuery]);

  useEffect(() => {
    const handleOutsideClick = (event) => {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutsideClick);
    return () => document.removeEventListener('mousedown', handleOutsideClick);
  }, []);

  const navigableOptions = useMemo(() => {
    const list = [];
    for (const prod of suggestions.products || []) {
      list.push({ type: 'product', label: prod.name, to: `${ROUTES.PRODUCTS}/${prod.slug}` });
    }
    for (const cat of suggestions.categories || []) {
      list.push({ type: 'category', label: cat.name, to: `${ROUTES.CATEGORIES}/${cat.slug}` });
    }
    return list;
  }, [suggestions]);

  const submitSearch = (targetQuery = query) => {
    const trimmed = targetQuery.trim();
    setOpen(false);
    if (onNavigate) onNavigate();
    navigate(trimmed ? `${ROUTES.SEARCH}?q=${encodeURIComponent(trimmed)}` : ROUTES.PRODUCTS);
  };

  const handleKeyDown = (event) => {
    if (event.key === 'Escape') {
      setOpen(false);
      return;
    }
    if (!open || navigableOptions.length === 0) return;

    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setActiveIndex((prev) => (prev + 1) % navigableOptions.length);
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setActiveIndex((prev) => (prev <= 0 ? navigableOptions.length - 1 : prev - 1));
    } else if (event.key === 'Enter' && activeIndex >= 0) {
      event.preventDefault();
      const chosen = navigableOptions[activeIndex];
      if (chosen) {
        setOpen(false);
        if (onNavigate) onNavigate();
        navigate(chosen.to);
      }
    }
  };

  const hasQuery = query.trim().length >= 2;
  const hasMatches =
    (suggestions.products?.length || 0) > 0 || (suggestions.categories?.length || 0) > 0;

  return (
    <div ref={containerRef} className={`relative w-full ${className}`}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          submitSearch();
        }}
        role="search"
        className="relative flex items-center"
      >
        <Search className="pointer-events-none absolute left-3.5 h-4 w-4 text-muted" aria-hidden="true" />
        <input
          type="search"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setOpen(true);
          }}
          onFocus={() => setOpen(true)}
          onKeyDown={handleKeyDown}
          placeholder={placeholder}
          aria-label="Search wholesale vegetables"
          aria-autocomplete="list"
          aria-expanded={open && hasQuery}
          className="h-10 w-full rounded-xl border border-gray-200 bg-surface pl-10 pr-20 text-sm text-dark placeholder:text-muted focus:border-primary focus:bg-white focus:outline-none focus:ring-2 focus:ring-primary/20"
        />
        {query && (
          <button
            type="button"
            onClick={() => {
              setQuery('');
              setSuggestions({ products: [], categories: [] });
              setActiveIndex(-1);
            }}
            aria-label="Clear search"
            className="absolute right-14 rounded-lg p-1 text-muted hover:text-dark"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        )}
        <button
          type="submit"
          className="absolute right-1.5 rounded-lg bg-primary px-2.5 py-1.5 text-xs font-semibold text-white transition hover:bg-primary-dark"
        >
          Go
        </button>
      </form>

      {open && hasQuery && (
        <div
          role="listbox"
          className="absolute left-0 right-0 top-full z-50 mt-1.5 overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-xl"
        >
          {loading ? (
            <div className="flex items-center gap-2 px-4 py-3 text-sm text-muted">
              <Loader2 className="h-4 w-4 animate-spin text-primary" aria-hidden="true" />
              Searching wholesale produce...
            </div>
          ) : !hasMatches ? (
            <div className="px-4 py-3 text-sm text-muted">
              No quick matches for &ldquo;{query.trim()}&rdquo;. Press Enter to see full search results.
            </div>
          ) : (
            <div className="max-h-80 divide-y divide-gray-100 overflow-y-auto">
              {(suggestions.products || []).length > 0 && (
                <div className="p-2">
                  <p className="px-2 pb-1 text-[11px] font-semibold uppercase tracking-wider text-muted">
                    Vegetables
                  </p>
                  {suggestions.products.map((prod, idx) => (
                    <Link
                      key={prod.id}
                      to={`${ROUTES.PRODUCTS}/${prod.slug}`}
                      onClick={() => {
                        setOpen(false);
                        if (onNavigate) onNavigate();
                      }}
                      className={`flex items-center justify-between gap-3 rounded-xl px-2.5 py-2 text-sm transition ${
                        idx === activeIndex ? 'bg-mint-bg text-primary-dark' : 'hover:bg-surface'
                      }`}
                    >
                      <div className="min-w-0">
                        <p className="truncate font-semibold text-dark">{prod.name}</p>
                        <p className="text-xs text-muted">
                          {prod.categoryName} · {prod.sku}
                        </p>
                      </div>
                      <span className="shrink-0 text-xs font-bold text-primary">
                        {formatCurrency(prod.basePrice)}/{formatUnitLabel(prod.baseUnit)}
                      </span>
                    </Link>
                  ))}
                </div>
              )}

              {(suggestions.categories || []).length > 0 && (
                <div className="p-2">
                  <p className="px-2 pb-1 text-[11px] font-semibold uppercase tracking-wider text-muted">
                    Categories
                  </p>
                  {suggestions.categories.map((cat, idx) => {
                    const flatIdx = (suggestions.products?.length || 0) + idx;
                    return (
                      <Link
                        key={cat.id}
                        to={`${ROUTES.CATEGORIES}/${cat.slug}`}
                        onClick={() => {
                          setOpen(false);
                          if (onNavigate) onNavigate();
                        }}
                        className={`flex items-center justify-between rounded-xl px-2.5 py-2 text-sm transition ${
                          flatIdx === activeIndex ? 'bg-mint-bg text-primary-dark' : 'hover:bg-surface'
                        }`}
                      >
                        <span className="inline-flex items-center gap-2 font-medium text-dark">
                          <FolderTree className="h-4 w-4 text-primary" aria-hidden="true" />
                          {cat.name}
                        </span>
                        <span className="text-xs text-muted">{cat.productCount} items</span>
                      </Link>
                    );
                  })}
                </div>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
