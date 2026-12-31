import { useEffect, useState } from 'react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { forecastService } from '../../services/forecastService';

export default function ForecastAccuracy() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setRows(await forecastService.getAccuracyMetrics());
    } catch (err) {
      setError(err?.message || 'Unable to load forecast accuracy evaluations.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <DashboardLayout
      title="Rolling-Origin Forecast Accuracy Monitor"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Forecasting' }, { label: 'Model Accuracy' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <AnalyticsToolbar onRefresh={load} loading={loading} />
        {loading ? (
          <LoadingSpinner label="Loading MAE, RMSE & WAPE backtest evaluations..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                <tr>
                  <th className="px-4 py-3">Product</th>
                  <th className="px-4 py-3">Model</th>
                  <th className="px-4 py-3">Samples</th>
                  <th className="px-4 py-3">MAE</th>
                  <th className="px-4 py-3">RMSE</th>
                  <th className="px-4 py-3">WAPE %</th>
                  <th className="px-4 py-3">Baseline MAE</th>
                  <th className="px-4 py-3">Winner</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {rows.map((r, i) => (
                  <tr key={`${r.productId}-${r.modelName}-${i}`} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium">{r.productName}</td>
                    <td className="px-4 py-3 font-mono text-xs">{r.modelName}</td>
                    <td className="px-4 py-3">{r.sampleCount}</td>
                    <td className="px-4 py-3">{r.maeValue}</td>
                    <td className="px-4 py-3">{r.rmseValue}</td>
                    <td className="px-4 py-3">{r.wapePct}%</td>
                    <td className="px-4 py-3">{r.baselineMae}</td>
                    <td className="px-4 py-3">
                      {r.bestModel && (
                        <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">BEST MODEL</span>
                      )}
                    </td>
                  </tr>
                ))}
                {rows.length === 0 && (
                  <tr><td colSpan={8} className="px-4 py-6 text-center text-gray-500">No chronological backtests yet. Run a Demand Forecast first.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
