import { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  Boxes,
  Clock,
  Download,
  IndianRupee,
  Package,
  RefreshCw,
  Trash2,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import Button from '../common/Button';
import ErrorMessage from '../common/ErrorMessage';
import LoadingSpinner from '../common/LoadingSpinner';
import StatCard from '../dashboard/StatCard';
import { inventoryService } from '../../services/inventoryService';
import { reportService } from '../../services/reportService';
import { formatCurrency, formatQuantity } from '../../utils/currencyFormatter';

export default function InventoryDashboardView({ scope = 'admin' }) {
  const isAdmin = scope === 'admin';
  const [metrics, setMetrics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [banner, setBanner] = useState('');

  const loadMetrics = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await reportService.getInventoryDashboard(scope);
      setMetrics(data);
    } catch (err) {
      setError(err?.message || 'Unable to load inventory report metrics.');
    } finally {
      setLoading(false);
    }
  }, [scope]);

  useEffect(() => {
    loadMetrics();
  }, [loadMetrics]);

  const handleExpirySweep = async () => {
    try {
      const res = await inventoryService.triggerExpirySweep();
      setBanner(
        `Expiry check completed: ${res?.expiredBatchesProcessed ?? 0} expired batch(es) processed, ${
          res?.expiringSoonAlertsCreated ?? 0
        } expiring-soon alert(s) created.`
      );
      await loadMetrics();
    } catch (err) {
      setError(err?.message || 'Unable to run expiry sweep.');
    }
  };

  if (loading) {
    return <LoadingSpinner label="Loading real-time inventory analytics..." />;
  }

  if (error) {
    return <ErrorMessage message={error} onRetry={loadMetrics} />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-bold text-dark">
            {isAdmin ? 'Platform Inventory Overview' : 'My Inventory Overview'}
          </h2>
          <p className="text-xs text-muted">
            Backed directly by MySQL `inventory_batches`, `inventory_movements`, and `wastage_records`. Units are grouped separately without mixing incompatible measures.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={loadMetrics}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
          {isAdmin && (
            <Button variant="outline" size="sm" onClick={handleExpirySweep}>
              <Clock className="h-4 w-4" /> Run Expiry Check
            </Button>
          )}
          <Button
            variant="outline"
            size="sm"
            onClick={() => reportService.exportInventoryCsv(scope, 'batches')}
          >
            <Download className="h-4 w-4" /> Export Batches CSV
          </Button>
          <Button
            variant="outline"
            size="sm"
            onClick={() => reportService.exportInventoryCsv(scope, 'wastage')}
          >
            <Download className="h-4 w-4" /> Export Wastage CSV
          </Button>
        </div>
      </div>

      {banner && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {banner}
        </div>
      )}

      {/* Key Metrics Grid */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          title="Total Products"
          value={metrics?.totalProducts ?? 0}
          subtitle={`Active: ${metrics?.activeProducts ?? 0} · Pending: ${metrics?.pendingApprovalProducts ?? 0}`}
          icon={Package}
        />
        <StatCard
          title="Low-Stock Alerts"
          value={metrics?.lowStockCount ?? 0}
          subtitle={`Out of stock: ${metrics?.outOfStockCount ?? 0}`}
          icon={AlertTriangle}
          tone="amber"
        />
        <StatCard
          title="Expiring Batches"
          value={metrics?.expiringSoonBatchCount ?? 0}
          subtitle={`Expired historical: ${metrics?.expiredBatchCount ?? 0}`}
          icon={Clock}
          tone="red"
        />
        <StatCard
          title="Stock Valuation"
          value={
            metrics?.totalInventoryValuation != null
              ? formatCurrency(metrics.totalInventoryValuation)
              : 'Restricted'
          }
          subtitle={`Wastage Impact: ${formatCurrency(metrics?.totalWastageCostImpact ?? 0)}`}
          icon={IndianRupee}
        />
      </div>

      {/* Unit-Separated Stock Table */}
      <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
        <h3 className="mb-3 flex items-center gap-2 font-display text-base font-bold text-dark">
          <Boxes className="h-4 w-4 text-primary" /> Available Stock Grouped by Selling Unit
        </h3>
        {!metrics?.stockByUnit?.length ? (
          <p className="text-sm text-muted">No active stock batches recorded yet.</p>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {metrics.stockByUnit.map((u) => (
              <div key={u.unit} className="rounded-xl border border-emerald-100 bg-mint-bg/40 p-4">
                <div className="text-xs font-bold uppercase tracking-wider text-primary">{u.unit}</div>
                <div className="mt-1 font-display text-xl font-bold text-dark">
                  {formatQuantity(u.totalSellableStock, u.unit)}
                </div>
                <div className="mt-1 text-xs text-muted">
                  {u.productCount} product(s) · Reserved: {formatQuantity(u.totalReservedStock, u.unit)}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Recharts Visualizations */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
          <h3 className="mb-4 font-display text-base font-bold text-dark">
            Category Product Distribution
          </h3>
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={metrics?.categoryDistribution || []}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                <XAxis dataKey="categoryName" tick={{ fontSize: 11 }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                <Tooltip />
                <Legend />
                <Bar dataKey="productCount" name="Total" fill="#166534" radius={[6, 6, 0, 0]} />
                <Bar dataKey="activeProductCount" name="Active" fill="#22C55E" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
          <h3 className="mb-4 flex items-center gap-2 font-display text-base font-bold text-dark">
            <Trash2 className="h-4 w-4 text-danger" /> Wastage Cost Impact by Reason
          </h3>
          {!metrics?.wastageByReason?.length ? (
            <p className="text-sm text-muted">No wastage events recorded.</p>
          ) : (
            <div className="h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={metrics.wastageByReason}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                  <XAxis dataKey="reason" tick={{ fontSize: 11 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Bar dataKey="totalCostImpact" name="Cost Impact (₹)" fill="#DC2626" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </div>
      </div>

      {/* Recent Stock Movements */}
      <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
        <h3 className="mb-3 font-display text-base font-bold text-dark">Recent Stock Movements</h3>
        {!metrics?.recentMovements?.length ? (
          <p className="text-sm text-muted">No stock movements logged yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-100 text-left text-xs">
              <thead className="bg-surface font-semibold uppercase text-muted">
                <tr>
                  <th className="px-3 py-2">When</th>
                  <th className="px-3 py-2">Product</th>
                  <th className="px-3 py-2">Batch</th>
                  <th className="px-3 py-2">Type</th>
                  <th className="px-3 py-2">Qty</th>
                  <th className="px-3 py-2">Before → After</th>
                  <th className="px-3 py-2">Reason</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {metrics.recentMovements.map((m) => (
                  <tr key={m.id}>
                    <td className="px-3 py-2 text-muted">{new Date(m.createdAt).toLocaleString()}</td>
                    <td className="px-3 py-2 font-semibold text-dark">{m.productName}</td>
                    <td className="px-3 py-2 font-mono">{m.batchNumber}</td>
                    <td className="px-3 py-2 font-semibold">{m.movementType}</td>
                    <td className="px-3 py-2">{formatQuantity(m.quantity, m.unit)}</td>
                    <td className="px-3 py-2">
                      {m.stockBefore ?? '-'} → {m.stockAfter ?? '-'}
                    </td>
                    <td className="px-3 py-2 text-muted">{m.reason || m.remarks || '-'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
