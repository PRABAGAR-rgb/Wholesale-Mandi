import { RefreshCw } from 'lucide-react';
import Button from '../common/Button';

export default function AnalyticsToolbar({
  period,
  onPeriodChange,
  fromDate,
  toDate,
  onFromDateChange,
  onToDateChange,
  onRefresh,
  loading = false,
  showPeriodPresets = false,
  extraActions = null,
}) {
  const presets = ['TODAY', '7D', 'MONTH', '30D', 'FY'];

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
      <div className="flex flex-wrap items-center gap-2">
        {showPeriodPresets &&
          presets.map((p) => (
            <button
              key={p}
              type="button"
              onClick={() => onPeriodChange?.(p)}
              className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                period === p
                  ? 'bg-emerald-800 text-white'
                  : 'border border-gray-200 bg-gray-50 text-gray-700 hover:bg-emerald-50'
              }`}
            >
              {p}
            </button>
          ))}
        {onFromDateChange && (
          <div className="flex items-center gap-2 text-xs text-gray-600">
            <span>From</span>
            <input
              type="date"
              value={fromDate || ''}
              onChange={(e) => onFromDateChange(e.target.value)}
              className="rounded-lg border border-gray-200 px-2.5 py-1.5 text-xs"
            />
            <span>To</span>
            <input
              type="date"
              value={toDate || ''}
              onChange={(e) => onToDateChange(e.target.value)}
              className="rounded-lg border border-gray-200 px-2.5 py-1.5 text-xs"
            />
          </div>
        )}
      </div>
      <div className="flex flex-wrap items-center gap-2">
        {extraActions}
        {onRefresh && (
          <Button type="button" variant="outline" size="sm" onClick={onRefresh} disabled={loading}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </Button>
        )}
      </div>
    </div>
  );
}
