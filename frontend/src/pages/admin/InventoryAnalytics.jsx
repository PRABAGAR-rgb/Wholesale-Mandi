import { useEffect, useState } from 'react';
import { AlertTriangle, Boxes, Layers } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function InventoryAnalytics() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await analyticsService.getInventoryAnalytics());
    } catch (err) {
      setError(err?.message || 'Unable to load inventory analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  return (
    <DashboardLayout
      title="Inventory & Valuation Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Inventory' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <AnalyticsToolbar onRefresh={load} loading={loading} />
        {loading ? (
          <LoadingSpinner label="Computing batch valuation & expiry exposure..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Stock Valuation" value={formatCurrency(data.totalStockValuation)} subtitle={`Available: ${Number(data.totalAvailableQtyKg).toFixed(1)} kg`} icon={Boxes} />
              <StatCard title="SKU Coverage" value={`${data.inStockSkus} / ${data.totalSkus}`} subtitle={`Low: ${data.lowStockSkus} · OOS: ${data.outOfStockSkus}`} icon={Layers} />
              <StatCard title="Expiring Within 3d" value={data.expiringWithin3DaysCount} subtitle={`Within 7d: ${data.expiringWithin7DaysCount}`} tone={data.expiringWithin3DaysCount > 0 ? 'amber' : 'green'} icon={AlertTriangle} />
              <StatCard title="Expired Batches" value={data.expiredBatchesCount} subtitle={`Reserved: ${Number(data.totalReservedQtyKg).toFixed(1)} kg`} tone={data.expiredBatchesCount > 0 ? 'red' : 'green'} icon={AlertTriangle} />
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <div className="border-b border-gray-100 px-5 py-3">
                <h3 className="font-display text-base font-bold text-dark">Batches Approaching Expiry (Next 7 Days)</h3>
              </div>
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Batch #</th>
                    <th className="px-4 py-3">Vegetable</th>
                    <th className="px-4 py-3">Available (KG)</th>
                    <th className="px-4 py-3">Expiry Date</th>
                    <th className="px-4 py-3">Days Left</th>
                    <th className="px-4 py-3">Value</th>
                    <th className="px-4 py-3">Risk Level</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(data.expiringBatches || []).map((b) => (
                    <tr key={b.batchId} className="hover:bg-gray-50">
                      <td className="px-4 py-3 font-medium">{b.batchNumber}</td>
                      <td className="px-4 py-3">{b.productName}</td>
                      <td className="px-4 py-3">{Number(b.availableQtyKg).toFixed(2)} kg</td>
                      <td className="px-4 py-3">{b.expiryDate}</td>
                      <td className="px-4 py-3 font-semibold">{b.daysToExpiry}d</td>
                      <td className="px-4 py-3">{formatCurrency(b.estimatedValue)}</td>
                      <td className="px-4 py-3">
                        <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-800">{b.riskLevel}</span>
                      </td>
                    </tr>
                  ))}
                  {(!data.expiringBatches || data.expiringBatches.length === 0) && (
                    <tr><td colSpan={7} className="px-4 py-6 text-center text-gray-500">No active batches expiring in the next 7 days.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
