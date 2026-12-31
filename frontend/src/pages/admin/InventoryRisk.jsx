import { useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { forecastService } from '../../services/forecastService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function InventoryRisk() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setRows(await forecastService.getInventoryRisk());
    } catch (err) {
      setError(err?.message || 'Unable to load inventory expiry risk.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleScan = async () => {
    setScanning(true);
    try {
      setRows(await forecastService.scanInventoryRisk());
    } catch (err) {
      setError(err?.message || 'Inventory risk scan failed.');
    } finally {
      setScanning(false);
    }
  };

  return (
    <DashboardLayout
      title="Inventory Expiry & Spoilage Risk Prediction"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Intelligence' }, { label: 'Inventory Risk' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex justify-end rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <Button variant="primary" size="sm" onClick={handleScan} disabled={scanning}>
            <RefreshCw className={`h-4 w-4 ${scanning ? 'animate-spin' : ''}`} />
            Run Expiry Risk Assessment
          </Button>
        </div>

        {loading ? (
          <LoadingSpinner label="Calculating expected batch sell-through vs expiry..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                <tr>
                  <th className="px-4 py-3">Batch #</th>
                  <th className="px-4 py-3">Vegetable</th>
                  <th className="px-4 py-3">Avail (KG)</th>
                  <th className="px-4 py-3">Days Left</th>
                  <th className="px-4 py-3">At-Risk (KG)</th>
                  <th className="px-4 py-3">At-Risk Value</th>
                  <th className="px-4 py-3">Risk</th>
                  <th className="px-4 py-3">Recommended Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {rows.map((r) => (
                  <tr key={r.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium">{r.batchNumber}</td>
                    <td className="px-4 py-3">{r.productName}</td>
                    <td className="px-4 py-3">{Number(r.availableQtyKg).toFixed(1)}</td>
                    <td className="px-4 py-3 font-semibold">{r.daysRemainingToExpiry}d</td>
                    <td className="px-4 py-3 text-red-600 font-semibold">{Number(r.atRiskQtyKg).toFixed(1)} kg</td>
                    <td className="px-4 py-3">{formatCurrency(r.atRiskValue)}</td>
                    <td className="px-4 py-3"><span className="rounded bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">{r.riskLevel}</span></td>
                    <td className="px-4 py-3 text-xs text-gray-600">{r.recommendedAction}</td>
                  </tr>
                ))}
                {rows.length === 0 && (
                  <tr><td colSpan={8} className="px-4 py-6 text-center text-gray-500">Click "Run Expiry Risk Assessment" to evaluate perishable batches.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
