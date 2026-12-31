import { useEffect, useState } from 'react';
import { SlidersHorizontal, X } from 'lucide-react';

const GRADES = [
  { value: 'GRADE_A', label: 'Grade A' },
  { value: 'GRADE_B', label: 'Grade B' },
  { value: 'GRADE_C', label: 'Grade C' },
];

const UNITS = [
  { value: 'KG', label: 'Kilogram (kg)' },
  { value: 'GRAM', label: 'Gram (g)' },
  { value: 'PIECE', label: 'Piece' },
  { value: 'BAG', label: 'Bag' },
  { value: 'CRATE', label: 'Crate' },
  { value: 'BUNCH', label: 'Bunch' },
  { value: 'BOX', label: 'Box' },
];

export default function ProductFilters({
  filters = {},
  categories = [],
  suppliers = [],
  onApply,
  onClear,
  hideCategoryFilter = false,
}) {
  const [draft, setDraft] = useState(filters);

  useEffect(() => {
    setDraft(filters);
  }, [filters]);

  const handleSubmit = (event) => {
    event.preventDefault();
    onApply(draft);
  };

  const updateField = (key, value) => {
    setDraft((prev) => ({ ...prev, [key]: value }));
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-5 rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
      <div className="flex items-center justify-between border-b border-gray-100 pb-3">
        <span className="inline-flex items-center gap-2 font-display text-sm font-bold text-dark">
          <SlidersHorizontal className="h-4 w-4 text-primary" aria-hidden="true" />
          Filter Produce
        </span>
        <button
          type="button"
          onClick={onClear}
          className="inline-flex items-center gap-1 text-xs font-semibold text-muted hover:text-danger"
        >
          <X className="h-3.5 w-3.5" aria-hidden="true" />
          Clear All
        </button>
      </div>

      {!hideCategoryFilter && (
        <div>
          <label htmlFor="filter-category" className="block text-xs font-semibold text-dark">
            Category
          </label>
          <select
            id="filter-category"
            value={draft.category || ''}
            onChange={(e) => updateField('category', e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
          >
            <option value="">All Categories</option>
            {categories.map((cat) => (
              <option key={cat.slug} value={cat.slug}>
                {cat.name} ({cat.productCount ?? 0})
              </option>
            ))}
          </select>
        </div>
      )}

      <div>
        <span className="block text-xs font-semibold text-dark">Price Range (₹ per base unit)</span>
        <div className="mt-1.5 grid grid-cols-2 gap-2">
          <div>
            <label htmlFor="filter-min-price" className="sr-only">
              Minimum Price
            </label>
            <input
              id="filter-min-price"
              type="number"
              min="0"
              step="1"
              placeholder="Min ₹"
              value={draft.minPrice || ''}
              onChange={(e) => updateField('minPrice', e.target.value)}
              className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="filter-max-price" className="sr-only">
              Maximum Price
            </label>
            <input
              id="filter-max-price"
              type="number"
              min="0"
              step="1"
              placeholder="Max ₹"
              value={draft.maxPrice || ''}
              onChange={(e) => updateField('maxPrice', e.target.value)}
              className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none"
            />
          </div>
        </div>
      </div>

      <div>
        <label htmlFor="filter-grade" className="block text-xs font-semibold text-dark">
          Quality Grade
        </label>
        <select
          id="filter-grade"
          value={draft.grade || ''}
          onChange={(e) => updateField('grade', e.target.value)}
          className="mt-1.5 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none"
        >
          <option value="">All Grades</option>
          {GRADES.map((g) => (
            <option key={g.value} value={g.value}>
              {g.label}
            </option>
          ))}
        </select>
      </div>

      <div>
        <label htmlFor="filter-unit" className="block text-xs font-semibold text-dark">
          Selling Unit
        </label>
        <select
          id="filter-unit"
          value={draft.unit || ''}
          onChange={(e) => updateField('unit', e.target.value)}
          className="mt-1.5 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none"
        >
          <option value="">All Units</option>
          {UNITS.map((u) => (
            <option key={u.value} value={u.value}>
              {u.label}
            </option>
          ))}
        </select>
      </div>

      {suppliers.length > 0 && (
        <div>
          <label htmlFor="filter-supplier" className="block text-xs font-semibold text-dark">
            Supplier
          </label>
          <select
            id="filter-supplier"
            value={draft.supplierId || ''}
            onChange={(e) => updateField('supplierId', e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none"
          >
            <option value="">All Suppliers</option>
            {suppliers.map((sup) => (
              <option key={sup.id} value={String(sup.id)}>
                {sup.name}
              </option>
            ))}
          </select>
        </div>
      )}

      <div>
        <label htmlFor="filter-max-moq" className="block text-xs font-semibold text-dark">
          Max Minimum Order Qty
        </label>
        <input
          id="filter-max-moq"
          type="number"
          min="1"
          step="1"
          placeholder="e.g. 25"
          value={draft.maxMinOrderQty || ''}
          onChange={(e) => updateField('maxMinOrderQty', e.target.value)}
          className="mt-1.5 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm text-dark focus:border-primary focus:outline-none"
        />
      </div>

      <div className="space-y-2.5 pt-1">
        <label className="flex cursor-pointer items-center gap-2.5 text-sm text-dark">
          <input
            type="checkbox"
            checked={Boolean(draft.availableOnly)}
            onChange={(e) => updateField('availableOnly', e.target.checked)}
            className="h-4 w-4 rounded border-gray-300 text-primary focus:ring-primary"
          />
          In-stock items only
        </label>

        <label className="flex cursor-pointer items-center gap-2.5 text-sm text-dark">
          <input
            type="checkbox"
            checked={Boolean(draft.organicOnly)}
            onChange={(e) => updateField('organicOnly', e.target.checked)}
            className="h-4 w-4 rounded border-gray-300 text-primary focus:ring-primary"
          />
          Organic produce only
        </label>
      </div>

      <div className="flex flex-col gap-2 pt-2">
        <button
          type="submit"
          className="w-full rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
        >
          Apply Filters
        </button>
      </div>
    </form>
  );
}
