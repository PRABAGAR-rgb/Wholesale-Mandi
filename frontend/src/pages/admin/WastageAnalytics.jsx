import { useEffect, useState } from 'react';
import { Trash2 } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function WastageAnalytics() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setData(await analyticsService.getWastageAnalytics(fromDate && toDate ? { fromDate, toDate } : {}));
    } catch (err) {
      setError(err?.message || 'Unable to load wastage analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <DashboardLayout
      title="Vegetable Wastage & Spoilage Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Wastage' }]}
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
          <LoadingSpinner label="Analyzing approved spoilage losses..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
              <StatCard title="Wasted Volume" value={`${Number(data.totalWastageQtyKg).toFixed(2)} kg`} icon={Trash2} />
              <StatCard title="Financial Cost Impact" value={formatCurrency(data.totalWastageCost)} tone="red" icon={Trash2} />
              <StatCard title="Wastage % of Stock Moved" value={`${data.wastagePctOfStockMoved}%`} icon={Trash2} />
              <StatCard title="Approved Incidents" value={data.totalWastageRecords} icon={Trash2} />
            </div>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Cost Impact by Reason</h3>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={data.byReason || []}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="key" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="costImpact" name="Loss (INR)" fill="#DC2626" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Top Affected Vegetables</h3>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={(data.byProduct || []).slice(0, 8)}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="key" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="qtyKg" name="Qty (KG)" fill="#F59E0B" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
