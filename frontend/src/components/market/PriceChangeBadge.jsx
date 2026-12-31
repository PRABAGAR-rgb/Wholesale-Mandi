import { Minus, TrendingDown, TrendingUp } from 'lucide-react';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function PriceChangeBadge({ trend, priceChange, priceChangePercent }) {
  if (!trend || trend === 'NO_HISTORY') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-gray-100 px-2.5 py-0.5 text-xs font-medium text-gray-600">
        No change recorded
      </span>
    );
  }

  if (trend === 'UP') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-red-50 px-2.5 py-0.5 text-xs font-semibold text-danger">
        <TrendingUp className="h-3.5 w-3.5" aria-hidden="true" />+{formatCurrency(priceChange)}
        {priceChangePercent !== null && priceChangePercent !== undefined
          ? ` (+${Number(priceChangePercent).toFixed(1)}%)`
          : ''}
      </span>
    );
  }

  if (trend === 'DOWN') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-primary">
        <TrendingDown className="h-3.5 w-3.5" aria-hidden="true" />
        {formatCurrency(priceChange)}
        {priceChangePercent !== null && priceChangePercent !== undefined
          ? ` (${Number(priceChangePercent).toFixed(1)}%)`
          : ''}
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-gray-100 px-2.5 py-0.5 text-xs font-semibold text-gray-700">
      <Minus className="h-3.5 w-3.5" aria-hidden="true" />
      Unchanged
    </span>
  );
}
