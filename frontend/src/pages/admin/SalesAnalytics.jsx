import { useEffect, useState } from 'react';
import { BarChart3, IndianRupee, ShoppingBag, Users } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SalesAnalytics() {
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
      const res = await analyticsService.getSalesAnalytics(fromDate && toDate ? { fromDate, toDate } : {});
      setData(res);
    } catch (err) {
      setError(err?.message || 'Unable to load sales analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const paymentMethodData = data?.paymentMethodRevenue
    ? Object.entries(data.paymentMethodRevenue).map(([method, amount]) => ({ method, amount: Number(amount) }))
    : [];

  return (
    <DashboardLayout
      title="Wholesale Sales Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Sales' }]}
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
          <LoadingSpinner label="Loading wholesale sales metrics..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Gross Sales" value={formatCurrency(data.grossSales)} subtitle={`Discounts: ${formatCurrency(data.discountTotal)}`} icon={IndianRupee} />
              <StatCard title="Net Sales" value={formatCurrency(data.netSales)} subtitle={`Refunds: ${formatCurrency(data.refundTotal)}`} icon={BarChart3} />
              <StatCard title="Total Orders" value={data.totalOrders} subtitle={`Completed: ${data.completedOrders} · Cancelled: ${data.cancelledOrders}`} icon={ShoppingBag} />
              <StatCard title="Volume & Repeat Rate" value={`${Number(data.totalQuantityKg).toFixed(1)} kg`} subtitle={`Repeat Orders: ${data.repeatCustomerOrderPct}%`} icon={Users} />
            </div>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Daily Net Revenue</h3>
                <div className="h-72">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={data.dailyTrend || []}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Line type="monotone" dataKey="netSales" name="Net Sales (INR)" stroke="#166534" strokeWidth={2} />
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Revenue by Payment Method</h3>
                <div className="h-72">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={paymentMethodData}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis dataKey="method" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="amount" name="Revenue (INR)" fill="#22C55E" radius={[4, 4, 0, 0]} />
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
