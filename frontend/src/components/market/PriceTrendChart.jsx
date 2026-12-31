import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { formatCurrency, formatUnitLabel } from '../../utils/currencyFormatter';

export default function PriceTrendChart({
  product,
  history = [],
  days = 30,
  onDaysChange,
  loading = false,
}) {
  const chartData = (history || []).map((pt) => ({
    date: new Date(pt.effectiveAt).toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
    }),
    price: Number(pt.newPrice),
    reason: pt.reason || 'Catalogue rate update',
  }));

  return (
    <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-gray-100 pb-4">
        <div>
          <h2 className="font-display text-lg font-bold text-dark">
            {product ? `${product.productName} — Recorded Catalogue Price History` : 'Select a vegetable'}
          </h2>
          <p className="mt-0.5 text-xs text-muted">
            Based strictly on recorded FreshBulk catalogue changes (no synthetic interpolation).
          </p>
        </div>

        <div className="inline-flex rounded-xl border border-gray-200 bg-surface p-1">
          {[7, 30].map((option) => (
            <button
              key={option}
              type="button"
              onClick={() => onDaysChange(option)}
              className={`rounded-lg px-3 py-1 text-xs font-semibold transition ${
                days === option ? 'bg-primary text-white shadow-xs' : 'text-muted hover:text-dark'
              }`}
            >
              {option} Days
            </button>
          ))}
        </div>
      </div>

      <div className="mt-5">
        {loading ? (
          <div className="h-64 animate-pulse rounded-xl bg-gray-100" />
        ) : chartData.length === 0 ? (
          <div className="flex h-56 items-center justify-center rounded-xl border border-dashed border-gray-200 bg-surface px-4 text-center text-sm text-muted">
            No historical price changes have been recorded for{' '}
            {product?.productName || 'this vegetable'} in the selected {days}-day window.
          </div>
        ) : (
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData} margin={{ top: 10, right: 20, left: 0, bottom: 5 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                <XAxis dataKey="date" tick={{ fontSize: 12, fill: '#6B7280' }} />
                <YAxis
                  tick={{ fontSize: 12, fill: '#6B7280' }}
                  tickFormatter={(val) => `₹${val}`}
                />
                <Tooltip
                  formatter={(value) => [
                    `${formatCurrency(value)}/${formatUnitLabel(product?.unit)}`,
                    'Catalogue Price',
                  ]}
                />
                <Line
                  type="monotone"
                  dataKey="price"
                  stroke="#166534"
                  strokeWidth={2.5}
                  dot={{ r: 4, fill: '#166534' }}
                  activeDot={{ r: 6 }}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>
    </div>
  );
}
