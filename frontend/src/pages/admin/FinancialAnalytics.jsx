import { useEffect, useState } from 'react';
import { IndianRupee, TrendingUp } from 'lucide-react';
import { Area, AreaChart, Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function FinancialAnalytics() {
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
      setData(await analyticsService.getFinancialAnalytics(fromDate && toDate ? { fromDate, toDate } : {}));
    } catch (err) {
      setError(err?.message || 'Unable to load financial analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const expData = data?.expenseByCategory
    ? Object.entries(data.expenseByCategory).map(([category, amount]) => ({ category, amount: Number(amount) }))
    : [];

  return (
    <DashboardLayout
      title="Financial Analytics (Profit, Cash Flow & GST Separation)"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Financials' }]}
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
          <LoadingSpinner label="Computing financial P&L & cash reconciliation..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Net Revenue (Excl. GST)" value={formatCurrency(data.netRevenue)} subtitle={`Gross: ${formatCurrency(data.grossSalesRevenue)}`} icon={IndianRupee} />
              <StatCard title="Gross Profit" value={formatCurrency(data.grossProfit)} subtitle={`Margin: ${data.grossMarginPct}% · COGS: ${formatCurrency(data.cogsAmount)}`} icon={TrendingUp} />
              <StatCard title="Net Profit" value={formatCurrency(data.netProfit)} subtitle={`Expenses: ${formatCurrency(data.operatingExpenses)} · Wastage: ${formatCurrency(data.wastageLoss)}`} tone={Number(data.netProfit) >= 0 ? 'green' : 'red'} icon={IndianRupee} />
              <StatCard title="Cash Collected vs GST" value={formatCurrency(data.paymentCollectedTotal)} subtitle={`GST Tax (Separated): ${formatCurrency(data.gstCollected)}`} icon={IndianRupee} />
            </div>

            <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
              {data.gstDisclaimer} Cash-inflow vs Operating Profit gap: <strong>{formatCurrency(data.cashInflowVsProfitGap)}</strong> | Receivables: <strong>{formatCurrency(data.outstandingReceivables)}</strong> | Supplier Payables: <strong>{formatCurrency(data.outstandingPayables)}</strong>
            </div>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Daily Net Revenue vs Gross Profit</h3>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={data.dailyFinancialTrend || []}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Area type="monotone" dataKey="netSales" name="Net Revenue" stroke="#166534" fill="#DCFCE7" />
                      <Area type="monotone" dataKey="netProfit" name="Gross Profit" stroke="#22C55E" fill="#BBF7D0" />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Posted Operating Expenses by Category</h3>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={expData}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="category" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="amount" name="Amount (INR)" fill="#166534" radius={[4, 4, 0, 0]} />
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
