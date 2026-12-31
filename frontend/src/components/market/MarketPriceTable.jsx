import { Link } from 'react-router-dom';
import { LineChart as LineChartIcon } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatUnitLabel } from '../../utils/currencyFormatter';
import PriceChangeBadge from './PriceChangeBadge';

export default function MarketPriceTable({ items = [], selectedSlug, onSelectProduct }) {
  return (
    <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full min-w-[700px] text-left text-sm">
          <thead className="bg-surface text-xs uppercase tracking-wider text-muted">
            <tr>
              <th className="px-4 py-3.5 font-semibold">Vegetable</th>
              <th className="px-4 py-3.5 font-semibold">Category</th>
              <th className="px-4 py-3.5 font-semibold">Current Catalogue Price</th>
              <th className="px-4 py-3.5 font-semibold">Previous Price</th>
              <th className="px-4 py-3.5 font-semibold">Change</th>
              <th className="px-4 py-3.5 font-semibold">Last Updated</th>
              <th className="px-4 py-3.5 font-semibold text-right">Trend</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-100">
            {items.map((item) => {
              const isSelected = selectedSlug === item.slug;
              return (
                <tr
                  key={item.productId}
                  className={isSelected ? 'bg-mint-bg/60' : 'hover:bg-surface/70'}
                >
                  <td className="px-4 py-3.5">
                    <Link
                      to={`${ROUTES.PRODUCTS}/${item.slug}`}
                      className="font-semibold text-dark hover:text-primary hover:underline"
                    >
                      {item.productName}
                    </Link>
                    {item.supplierName && (
                      <p className="text-xs text-muted">{item.supplierName}</p>
                    )}
                  </td>
                  <td className="px-4 py-3.5 text-muted">{item.categoryName}</td>
                  <td className="px-4 py-3.5 font-bold text-primary">
                    {formatCurrency(item.currentPrice)}/{formatUnitLabel(item.unit)}
                  </td>
                  <td className="px-4 py-3.5 text-muted">
                    {item.previousPrice !== null && item.previousPrice !== undefined
                      ? `${formatCurrency(item.previousPrice)}/${formatUnitLabel(item.unit)}`
                      : '—'}
                  </td>
                  <td className="px-4 py-3.5">
                    <PriceChangeBadge
                      trend={item.trend}
                      priceChange={item.priceChange}
                      priceChangePercent={item.priceChangePercent}
                    />
                  </td>
                  <td className="px-4 py-3.5 text-xs text-muted">
                    {item.lastUpdatedAt
                      ? new Date(item.lastUpdatedAt).toLocaleDateString('en-IN', {
                          day: '2-digit',
                          month: 'short',
                          year: 'numeric',
                        })
                      : '—'}
                  </td>
                  <td className="px-4 py-3.5 text-right">
                    <button
                      type="button"
                      onClick={() => onSelectProduct(item)}
                      className={`inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-semibold transition ${
                        isSelected
                          ? 'bg-primary text-white'
                          : 'border border-gray-200 bg-white text-dark hover:border-primary hover:text-primary'
                      }`}
                    >
                      <LineChartIcon className="h-3.5 w-3.5" aria-hidden="true" />
                      {isSelected ? 'Viewing' : 'History'}
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
