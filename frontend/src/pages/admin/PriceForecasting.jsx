import { useEffect, useState } from 'react';
import { TrendingUp } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { forecastService } from '../../services/forecastService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function PriceForecasting() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [board, setBoard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setBoard(await forecastService.getPriceForecasts(7));
    } catch (err) {
      setError(err?.message || 'Unable to load price forecasts.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleRun = async () => {
    setRunning(true);
    setError('');
    try {
      setBoard(await forecastService.generatePriceForecasts(7));
    } catch (err) {
      setError(err?.message || 'Price forecast generation failed.');
    } finally {
      setRunning(false);
    }
  };

  return (
    <DashboardLayout
      title="Advisory Vegetable Price & Margin Forecasting"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Forecasting' }, { label: 'Price Trends' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <p className="text-xs text-gray-600">
            Advisory price & volatility guidance only — never alters live customer selling prices automatically.
          </p>
          <Button variant="primary" size="sm" onClick={handleRun} disabled={running}>
            <TrendingUp className="h-4 w-4" />
            {running ? 'Analyzing Price History...' : 'Run 7-Day Price Forecast'}
          </Button>
        </div>

        {loading ? (
          <LoadingSpinner label="Loading price volatility trends..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                <tr>
                  <th className="px-4 py-3">Vegetable</th>
                  <th className="px-4 py-3">Current Sell</th>
                  <th className="px-4 py-3">Projected Sell</th>
                  <th className="px-4 py-3">Volatility</th>
                  <th className="px-4 py-3">Expected Margin</th>
                  <th className="px-4 py-3">Trend</th>
                  <th className="px-4 py-3">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {(board?.forecasts || []).map((f, i) => (
                  <tr key={`${f.productId}-${i}`} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium">{f.productName}</td>
                    <td className="px-4 py-3">{formatCurrency(f.currentSellingPrice)}</td>
                    <td className="px-4 py-3 font-semibold text-emerald-800">{formatCurrency(f.predictedSellingPrice)}</td>
                    <td className="px-4 py-3">{f.volatilityPct}%</td>
                    <td className="px-4 py-3">{f.expectedMarginPct}%</td>
                    <td className="px-4 py-3 font-semibold">{f.trendDirection}</td>
                    <td className="px-4 py-3 text-xs text-gray-600">{f.dataQuality}</td>
                  </tr>
                ))}
                {(!board?.forecasts || board.forecasts.length === 0) && (
                  <tr><td colSpan={7} className="px-4 py-6 text-center text-gray-500">Click "Run 7-Day Price Forecast" to analyze price volatility.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
