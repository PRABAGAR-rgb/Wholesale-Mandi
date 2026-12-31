import { useEffect, useState } from 'react';
import { Users } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function CustomerAnalytics() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async (persist = false) => {
    setLoading(true);
    setError('');
    try {
      setData(await analyticsService.getCustomerAnalytics(persist));
    } catch (err) {
      setError(err?.message || 'Unable to load customer RFM and credit aging analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(false);
  }, []);

  const segData = data?.segmentCounts
    ? Object.entries(data.segmentCounts).map(([segment, count]) => ({ segment, count }))
    : [];
  const agingData = data?.creditAgingBuckets
    ? Object.entries(data.creditAgingBuckets).map(([bucket, amount]) => ({ bucket, amount: Number(amount) }))
    : [];

  return (
    <DashboardLayout
      title="Customer RFM & Credit Aging Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Customers' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <AnalyticsToolbar
          onRefresh={() => load(false)}
          loading={loading}
          extraActions={
            <Button size="sm" variant="primary" onClick={() => load(true)} disabled={loading}>
              Persist RFM Segments
            </Button>
          }
        />

        {loading ? (
          <LoadingSpinner label="Computing wholesale buyer RFM & credit aging..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={() => load(false)} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
              <StatCard title="Total B2B Buyers" value={data.totalCustomers} subtitle={`Active 30d: ${data.activeCustomersInPeriod}`} icon={Users} />
              <StatCard title="Repeat Buyers" value={data.repeatCustomers} subtitle={`At-Risk / Dormant: ${data.atRiskOrDormantCustomers}`} icon={Users} />
              <StatCard title="Total Receivables" value={formatCurrency(data.totalReceivables)} icon={Users} />
              <StatCard title="Overdue Balance" value={formatCurrency(data.totalOverdueReceivables)} tone={Number(data.totalOverdueReceivables) > 0 ? 'red' : 'green'} icon={Users} />
            </div>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">RFM Segment Distribution</h3>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={segData}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="segment" tick={{ fontSize: 10 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="count" name="Customers" fill="#166534" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Credit Aging Buckets (INR)</h3>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={agingData}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="bucket" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="amount" name="Receivable (INR)" fill="#F59E0B" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Business</th>
                    <th className="px-4 py-3">RFM Segment</th>
                    <th className="px-4 py-3">Orders</th>
                    <th className="px-4 py-3">Total Spend</th>
                    <th className="px-4 py-3">Credit Limit</th>
                    <th className="px-4 py-3">Credit Used</th>
                    <th className="px-4 py-3">Overdue</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(data.customers || []).map((c) => (
                    <tr key={c.customerId} className="hover:bg-gray-50">
                      <td className="px-4 py-3 font-medium text-gray-900">{c.businessName}</td>
                      <td className="px-4 py-3"><span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">{c.rfmSegment}</span></td>
                      <td className="px-4 py-3">{c.frequencyOrders}</td>
                      <td className="px-4 py-3 font-semibold">{formatCurrency(c.monetarySpend)}</td>
                      <td className="px-4 py-3">{formatCurrency(c.creditLimit)}</td>
                      <td className="px-4 py-3">{formatCurrency(c.creditUsed)} ({c.creditUtilizationPct}%)</td>
                      <td className="px-4 py-3 font-semibold text-red-600">{formatCurrency(c.overdueBalance)}</td>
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
