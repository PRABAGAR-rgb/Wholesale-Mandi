import { ArrowUpDown } from 'lucide-react';

const SORT_OPTIONS = [
  { value: 'relevance', label: 'Relevance' },
  { value: 'price,asc', label: 'Price: Low to High' },
  { value: 'price,desc', label: 'Price: High to Low' },
  { value: 'name,asc', label: 'Name: A to Z' },
  { value: 'name,desc', label: 'Name: Z to A' },
  { value: 'newest', label: 'Newest Products' },
];

export default function ProductSort({ value = 'relevance', onChange }) {
  return (
    <div className="flex items-center gap-2">
      <label htmlFor="catalogue-sort" className="inline-flex items-center gap-1 text-xs font-semibold text-muted">
        <ArrowUpDown className="h-3.5 w-3.5" aria-hidden="true" />
        Sort:
      </label>
      <select
        id="catalogue-sort"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm font-medium text-dark shadow-xs focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
      >
        {SORT_OPTIONS.map((opt) => (
          <option key={opt.value} value={opt.value}>
            {opt.label}
          </option>
        ))}
      </select>
    </div>
  );
}
