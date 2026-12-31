import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowDownRight,
  ArrowUpRight,
  IndianRupee,
  Package,
  ShoppingCart,
  TrendingUp,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

function GrowthPill({ growth }) {
  if (!growth) return null;
  const pct = Number(growth.percentageChange || 0);
  const pos = pct >= 0;
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold ${
        pos ? 'bg-emerald-50 text-emerald-700' : 'bg-red-50 text-red-700'
      }`}
    >
      {pos ? <ArrowUpRight className="h-3 w-3" /> : <ArrowDownRight className="h-3 w-3" />}
      {growth.noPriorBaseline ? 'New baseline' : `${pct.toFixed(1)}% ${growth.comparisonBasis || ''}`}
    </span>
  );
}

export default function BusinessIntelligence() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [period, setPeriod] = useState('30D');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async (nextPeriod = period, nextFrom = fromDate, nextTo = toDate) => {
    setLoading(true);
    setError('');
    try {
      const params = nextFrom && nextTo ? { fromDate: nextFrom, toDate: nextTo } : { period: nextPeriod };
      const res = await analyticsService.getExecutiveOverview(params);
      setData(res);
    } catch (err) {
      setError(err?.message || 'Unable to load executive business intelligence dashboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handlePeriod = (p) => {
    setPeriod(p);
    setFromDate('');
    setToDate('');
    loadData(p, '', '');
  };

  return (
    <DashboardLayout
      title="Executive Business Intelligence"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Executive BI' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <AnalyticsToolbar
          showPeriodPresets
          period={period}
          onPeriodChange={handlePeriod}
          fromDate={fromDate}
          toDate={toDate}
          onFromDateChange={setFromDate}
          onToDateChange={setToDate}
          onRefresh={() => loadData()}
          loading={loading}
        />

        {loading ? (
          <LoadingSpinner label="Aggregating wholesale KPIs from MySQL..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={() => loadData()} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard
                title="Today / Month Revenue"
                value={formatCurrency(data.todayRevenue)}
                subtitle={`MTD: ${formatCurrency(data.monthRevenue)} · YTD: ${formatCurrency(data.yearRevenue)}`}
                icon={IndianRupee}
              />
              <StatCard
                title="Period Net Sales"
                value={formatCurrency(data.netSales)}
                subtitle={<GrowthPill growth={data.revenueGrowth} />}
                icon={TrendingUp}
              />
              <StatCard
                title="Net Profit"
                value={formatCurrency(data.netProfit)}
                subtitle={<GrowthPill growth={data.profitGrowth} />}
                tone={Number(data.netProfit) >= 0 ? 'green' : 'red'}
                icon={IndianRupee}
              />
              <StatCard
                title="Orders & AOV"
                value={`${data.totalOrders} Orders`}
                subtitle={`AOV: ${formatCurrency(data.averageOrderValue)} · Done: ${data.completedOrders}`}
                icon={ShoppingCart}
              />
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard
                title="Inventory Valuation"
                value={formatCurrency(data.totalInventoryValuation)}
                subtitle={`Low Stock: ${data.lowStockSkus} · OOS: ${data.outOfStockSkus}`}
                icon={Package}
              />
              <StatCard
                title="Expiry & Wastage Risk"
                value={`${data.expiringSoonBatches} Expiring Batches`}
                subtitle={`Wastage Loss: ${formatCurrency(data.totalWastageLoss)}`}
                tone={data.expiringSoonBatches > 0 ? 'amber' : 'green'}
                icon={AlertTriangle}
              />
              <StatCard
                title="Payments & GST"
                value={formatCurrency(data.paymentCollected)}
                subtitle={`GST Tax: ${formatCurrency(data.gstCollected)} · Refunds: ${formatCurrency(data.refundsIssued)}`}
                icon={IndianRupee}
              />
              <StatCard
                title="Fulfillment & COD"
                value={`${data.deliveryOnTimePct}% On-Time`}
                subtitle={`Pending COD: ${formatCurrency(data.pendingCodSettlementAmount)}`}
                icon={TrendingUp}
              />
            </div>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm lg:col-span-2">
                <h3 className="mb-4 font-display text-base font-bold text-dark">
                  Daily Sales vs Gross Profit Trend ({data.fromDate} to {data.toDate})
                </h3>
                <div className="h-72">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={data.salesAndProfitTrend || []}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Area type="monotone" dataKey="netSales" name="Net Sales" stroke="#166534" fill="#DCFCE7" />
                      <Area type="monotone" dataKey="netProfit" name="Gross Margin" stroke="#22C55E" fill="#BBF7D0" />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <h3 className="mb-4 font-display text-base font-bold text-dark">Top Vegetable Categories</h3>
                <div className="h-72">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={data.topCategories || []} layout="vertical">
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis type="number" tick={{ fontSize: 11 }} />
                      <YAxis dataKey="categoryName" type="category" width={90} tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="revenue" name="Revenue (INR)" fill="#166534" radius={[0, 4, 4, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            </div>

            <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
              <div className="mb-3 flex items-center justify-between">
                <h3 className="font-display text-base font-bold text-dark">
                  Urgent Operational Alerts ({data.openSmartAlerts} open)
                </h3>
                <Link to={ROUTES.ADMIN_SMART_ALERTS} className="text-xs font-semibold text-emerald-700 hover:underline">
                  Manage Smart Alerts →
                </Link>
              </div>
              {(!data.urgentAlerts || data.urgentAlerts.length === 0) ? (
                <p className="text-sm text-gray-500">No urgent open alerts. Run an intelligence scan in Smart Alerts anytime.</p>
              ) : (
                <div className="divide-y divide-gray-100">
                  {data.urgentAlerts.map((a) => (
                    <div key={a.alertCode} className="flex flex-col justify-between gap-2 py-2.5 sm:flex-row sm:items-center">
                      <div>
                        <span className="mr-2 rounded bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">
                          {a.severity}
                        </span>
                        <span className="font-medium text-gray-900">{a.title}</span>
                        <p className="text-xs text-gray-500">{a.description}</p>
                      </div>
                      <span className="text-xs font-semibold text-gray-600">{a.status}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
