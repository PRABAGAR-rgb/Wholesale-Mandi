import { useEffect, useState } from 'react';
import { CreditCard } from 'lucide-react';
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

export default function PaymentAnalytics() {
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
      setData(await analyticsService.getPaymentAnalytics(fromDate && toDate ? { fromDate, toDate } : {}));
    } catch (err) {
      setError(err?.message || 'Unable to load payment analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const methodData = data?.methodAmounts
    ? Object.entries(data.methodAmounts).map(([method, amount]) => ({ method, amount: Number(amount) }))
    : [];

  return (
    <DashboardLayout
      title="Payment Collection & Gateway Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Payments' }]}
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
          <LoadingSpinner label="Analyzing payment attempts & gateway reconciliation..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Success Rate" value={`${data.successRatePct}%`} subtitle={`${data.successfulPayments} captured / ${data.failedPayments} failed`} icon={CreditCard} />
              <StatCard title="Online Gateway Collected" value={formatCurrency(data.onlineCollectedAmount)} icon={CreditCard} />
              <StatCard title="COD Collected" value={formatCurrency(data.codCollectedAmount)} subtitle={`Credit: ${formatCurrency(data.creditCollectedAmount)}`} icon={CreditCard} />
              <StatCard title="Refunds Processed" value={formatCurrency(data.totalRefundsProcessed)} tone={Number(data.totalRefundsProcessed) > 0 ? 'amber' : 'green'} icon={CreditCard} />
            </div>

            <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
              <h3 className="mb-4 font-display text-base font-bold text-dark">Collected Value by Payment Method</h3>
              <div className="h-72">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={methodData}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="method" tick={{ fontSize: 11 }} />
                    <YAxis tick={{ fontSize: 11 }} />
                    <Tooltip />
                    <Bar dataKey="amount" name="Collected (INR)" fill="#166534" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
