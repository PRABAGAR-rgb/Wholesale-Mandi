import { useEffect, useState } from 'react';
import { Package } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function ProductAnalytics() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [velocityFilter, setVelocityFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await analyticsService.getProductAnalytics(fromDate && toDate ? { fromDate, toDate } : {});
      setData(res);
    } catch (err) {
      setError(err?.message || 'Unable to load product performance analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const filtered = (data?.allProducts || []).filter((p) => {
    const matchVel = velocityFilter === 'ALL' || p.velocityClass === velocityFilter;
    const q = search.trim().toLowerCase();
    const matchQ = !q || p.productName.toLowerCase().includes(q) || p.sku.toLowerCase().includes(q);
    return matchVel && matchQ;
  });

  return (
    <DashboardLayout
      title="Vegetable Product Performance Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Products' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <AnalyticsToolbar
          fromDate={fromDate}
          toDate={toDate}
          onFromDateChange={setFromDate}
          onToDateChange={setToDate}
          onRefresh={load}
          loading={loading}
        />

        {loading ? (
          <LoadingSpinner label="Analyzing vegetable velocity & gross margins..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
              <StatCard title="Active Vegetables" value={data.totalActiveProducts} subtitle="Normalized KG tracking" icon={Package} />
              <StatCard title="Fast Moving" value={data.fastMovingCount} subtitle="High turnover SKUs" tone="green" icon={Package} />
              <StatCard title="Slow Moving" value={data.slowMovingCount} subtitle="Monitor reorder frequency" tone="amber" icon={Package} />
              <StatCard title="Dead Stock" value={data.deadStockCount} subtitle="Zero sales in window" tone="red" icon={Package} />
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
              <input
                type="text"
                placeholder="Search SKU or vegetable..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full max-w-xs rounded-lg border border-gray-200 px-3 py-1.5 text-sm"
              />
              <select
                value={velocityFilter}
                onChange={(e) => setVelocityFilter(e.target.value)}
                className="rounded-lg border border-gray-200 px-3 py-1.5 text-sm"
              >
                <option value="ALL">All Velocity Classes</option>
                <option value="FAST_MOVING">FAST_MOVING</option>
                <option value="MEDIUM_MOVING">MEDIUM_MOVING</option>
                <option value="SLOW_MOVING">SLOW_MOVING</option>
                <option value="DEAD_STOCK">DEAD_STOCK</option>
              </select>
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Vegetable</th>
                    <th className="px-4 py-3">Category</th>
                    <th className="px-4 py-3">Sold (KG)</th>
                    <th className="px-4 py-3">Net Revenue</th>
                    <th className="px-4 py-3">Gross Margin</th>
                    <th className="px-4 py-3">Wastage</th>
                    <th className="px-4 py-3">Velocity</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {filtered.map((p) => (
                    <tr key={p.productId} className="hover:bg-gray-50">
                      <td className="px-4 py-3 font-medium text-gray-900">{p.productName} <span className="text-xs text-gray-400">({p.sku})</span></td>
                      <td className="px-4 py-3 text-gray-600">{p.categoryName}</td>
                      <td className="px-4 py-3">{Number(p.soldQuantityKg).toFixed(2)} kg</td>
                      <td className="px-4 py-3 font-semibold text-emerald-800">{formatCurrency(p.netRevenue)}</td>
                      <td className="px-4 py-3">{formatCurrency(p.grossProfit)} ({p.grossMarginPct}%)</td>
                      <td className="px-4 py-3 text-amber-700">{Number(p.wastageQtyKg).toFixed(2)} kg ({p.wastageRatePct}%)</td>
                      <td className="px-4 py-3">
                        <span className="rounded-full bg-gray-100 px-2.5 py-0.5 text-xs font-semibold text-gray-800">{p.velocityClass}</span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
