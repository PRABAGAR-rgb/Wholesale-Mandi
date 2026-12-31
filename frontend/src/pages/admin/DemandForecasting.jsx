import { useEffect, useState } from 'react';
import { Sparkles } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { forecastService } from '../../services/forecastService';

export default function DemandForecasting() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [horizonDays, setHorizonDays] = useState(7);
  const [board, setBoard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState('');

  const load = async (h = horizonDays) => {
    setLoading(true);
    setError('');
    try {
      setBoard(await forecastService.getDemandForecasts(h));
    } catch (err) {
      setError(err?.message || 'Unable to load demand forecasts.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(7);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleRun = async () => {
    setRunning(true);
    setError('');
    try {
      setBoard(await forecastService.generateDemandForecasts(horizonDays));
    } catch (err) {
      setError(err?.message || 'Forecast generation failed.');
    } finally {
      setRunning(false);
    }
  };

  return (
    <DashboardLayout
      title="Vegetable Demand Forecasting Engine"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Forecasting' }, { label: 'Demand Forecast' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <div className="flex items-center gap-2">
            <span className="text-xs font-semibold text-gray-600">Horizon:</span>
            {[7, 14, 30].map((h) => (
              <button
                key={h}
                type="button"
                onClick={() => {
                  setHorizonDays(h);
                  load(h);
                }}
                className={`rounded-lg px-3 py-1.5 text-xs font-semibold ${
                  horizonDays === h ? 'bg-emerald-800 text-white' : 'bg-gray-100 text-gray-700 hover:bg-emerald-50'
                }`}
              >
                {h} Days
              </button>
            ))}
          </div>
          <Button variant="primary" size="sm" onClick={handleRun} disabled={running}>
            <Sparkles className="h-4 w-4" />
            {running ? 'Running Backtest & Forecast...' : `Run ${horizonDays}-Day Demand Forecast`}
          </Button>
        </div>

        {loading ? (
          <LoadingSpinner label="Loading statistical demand forecasts..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={() => load()} />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                <tr>
                  <th className="px-4 py-3">Vegetable</th>
                  <th className="px-4 py-3">Target Date</th>
                  <th className="px-4 py-3">Selected Model</th>
                  <th className="px-4 py-3">Predicted (KG)</th>
                  <th className="px-4 py-3">80% Interval (KG)</th>
                  <th className="px-4 py-3">Data Quality</th>
                  <th className="px-4 py-3">Diagnostics</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {(board?.forecasts || []).map((f, idx) => (
                  <tr key={`${f.productId}-${f.targetDate}-${idx}`} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium">{f.productName} <span className="text-xs text-gray-400">({f.sku})</span></td>
                    <td className="px-4 py-3">{f.targetDate}</td>
                    <td className="px-4 py-3 font-mono text-xs">{f.modelName}</td>
                    <td className="px-4 py-3 font-bold text-emerald-800">{Number(f.predictedQuantityKg).toFixed(2)} kg</td>
                    <td className="px-4 py-3 text-xs text-gray-600">{Number(f.lowerBoundQtyKg).toFixed(1)} – {Number(f.upperBoundQtyKg).toFixed(1)}</td>
                    <td className="px-4 py-3">
                      <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        f.dataQuality === 'INSUFFICIENT_DATA' ? 'bg-amber-100 text-amber-800' : 'bg-emerald-50 text-emerald-800'
                      }`}>
                        {f.dataQuality}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs text-gray-600">{f.statusMessage}</td>
                  </tr>
                ))}
                {(!board?.forecasts || board.forecasts.length === 0) && (
                  <tr><td colSpan={7} className="px-4 py-6 text-center text-gray-500">Click "Run Demand Forecast" to execute chronological statistical forecasting.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
