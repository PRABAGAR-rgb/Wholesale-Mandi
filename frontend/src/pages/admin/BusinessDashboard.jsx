import { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  Boxes,
  Clock,
  CreditCard,
  DollarSign,
  FileText,
  IndianRupee,
  Package,
  RefreshCw,
  RotateCcw,
  ShoppingCart,
  TrendingUp,
  Truck,
  Wallet,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const CHART_COLORS = ['#166534', '#22C55E', '#F59E0B', '#0EA5E9', '#6366F1', '#DC2626', '#14532D'];

function toIsoDate(d) {
  return d.toISOString().slice(0, 10);
}

function getPresetDates(preset) {
  const now = new Date();
  const to = toIsoDate(now);
  if (preset === 'TODAY') return { fromDate: to, toDate: to };
  if (preset === 'YESTERDAY') {
    const y = new Date(now);
    y.setDate(now.getDate() - 1);
    const yStr = toIsoDate(y);
    return { fromDate: yStr, toDate: yStr };
  }
  if (preset === '7D') {
    const d = new Date(now);
    d.setDate(now.getDate() - 6);
    return { fromDate: toIsoDate(d), toDate: to };
  }
  if (preset === 'MONTH') {
    const first = new Date(now.getFullYear(), now.getMonth(), 1);
    return { fromDate: toIsoDate(first), toDate: to };
  }
  const d = new Date(now);
  d.setDate(now.getDate() - 29);
  return { fromDate: toIsoDate(d), toDate: to };
}

export default function BusinessDashboard() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [preset, setPreset] = useState('30D');
  const [fromDate, setFromDate] = useState(() => getPresetDates('30D').fromDate);
  const [toDate, setToDate] = useState(() => getPresetDates('30D').toDate);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await erpService.getBusinessDashboard({ fromDate, toDate });
      setData(res);
    } catch (err) {
      setError(err?.message || 'Unable to load business ERP dashboard.');
    } finally {
      setLoading(false);
    }
  }, [fromDate, toDate]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const applyPreset = (nextPreset) => {
    setPreset(nextPreset);
    if (nextPreset !== 'CUSTOM') {
      const range = getPresetDates(nextPreset);
      setFromDate(range.fromDate);
      setToDate(range.toDate);
    }
  };

  return (
    <DashboardLayout
      title="Business ERP Dashboard"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Dashboard' }, { label: 'Business Overview' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {/* Date Range Filter Header */}
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="flex flex-wrap items-center gap-2">
            {[
              { id: 'TODAY', label: 'Today' },
              { id: 'YESTERDAY', label: 'Yesterday' },
              { id: '7D', label: 'Last 7 Days' },
              { id: '30D', label: 'Last 30 Days' },
              { id: 'MONTH', label: 'This Month' },
            ].map((p) => (
              <button
                key={p.id}
                type="button"
                onClick={() => applyPreset(p.id)}
                className={`rounded-xl px-3 py-1.5 text-xs font-semibold transition ${
                  preset === p.id
                    ? 'bg-primary text-white'
                    : 'border border-gray-200 bg-white text-dark hover:bg-mint-bg'
                }`}
              >
                {p.label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <input
              type="date"
              value={fromDate}
              onChange={(e) => {
                setPreset('CUSTOM');
                setFromDate(e.target.value);
              }}
              aria-label="From Date"
              className="rounded-xl border border-gray-200 px-3 py-1.5 text-xs"
            />
            <span className="text-xs text-muted">to</span>
            <input
              type="date"
              value={toDate}
              onChange={(e) => {
                setPreset('CUSTOM');
                setToDate(e.target.value);
              }}
              aria-label="To Date"
              className="rounded-xl border border-gray-200 px-3 py-1.5 text-xs"
            />
            <Button variant="outline" size="sm" onClick={loadDashboard}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
          </div>
        </div>

        {loading ? (
          <LoadingSpinner label="Calculating live business metrics..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={loadDashboard} />
        ) : (
          <>
            {/* Financial & Operational KPI Grid */}
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard
                title="Recognized Net Sales"
                value={formatCurrency(data?.recognizedSales)}
                subtitle={`Placed Orders (${data?.ordersCount ?? 0}): ${formatCurrency(data?.placedOrderValue)}`}
                icon={TrendingUp}
              />
              <StatCard
                title="Gross Profit"
                value={formatCurrency(data?.grossProfit)}
                subtitle={`COGS: ${formatCurrency(data?.cogs)}`}
                icon={IndianRupee}
              />
              <StatCard
                title="Operating Profit"
                value={formatCurrency(data?.operatingProfit)}
                subtitle={`Expenses: ${formatCurrency(data?.operatingExpenses)} · Wastage: ${formatCurrency(data?.stockWastageValue)}`}
                icon={DollarSign}
                tone={Number(data?.operatingProfit || 0) >= 0 ? 'green' : 'red'}
              />
              <StatCard
                title="Purchases (Accepted Value)"
                value={formatCurrency(data?.purchasesTotal)}
                subtitle={`Pending POs: ${data?.pendingPurchaseOrders ?? 0}`}
                icon={Truck}
              />
              <StatCard
                title="Collected Customer Payments"
                value={formatCurrency(data?.collectedCustomerPayments)}
                subtitle={`Overdue: ${formatCurrency(data?.overduePaymentsAmount)}`}
                icon={Wallet}
              />
              <StatCard
                title="Customer Receivables"
                value={formatCurrency(data?.outstandingCustomerCredit)}
                subtitle="Approved credit balances"
                icon={CreditCard}
                tone="amber"
              />
              <StatCard
                title="Supplier Payables"
                value={formatCurrency(data?.outstandingSupplierPayables)}
                subtitle="Outstanding purchase obligations"
                icon={ShoppingCart}
                tone="amber"
              />
              <StatCard
                title="Available Inventory Value"
                value={formatCurrency(data?.availableInventoryValue)}
                subtitle={`Timezone: ${data?.timezone || 'Asia/Kolkata'}`}
                icon={Boxes}
              />
              <StatCard
                title="Pending Purchase Orders"
                value={data?.pendingPurchaseOrders ?? 0}
                icon={Package}
                tone="amber"
              />
              <StatCard
                title="Pending Quotations"
                value={data?.pendingQuotations ?? 0}
                icon={FileText}
                tone="amber"
              />
              <StatCard
                title="Pending Customer Returns"
                value={data?.pendingReturnRequests ?? 0}
                icon={RotateCcw}
                tone="amber"
              />
              <StatCard
                title="Recognized Wastage Loss"
                value={formatCurrency(data?.stockWastageValue)}
                subtitle={`Overdue receivables: ${formatCurrency(data?.overduePaymentsAmount)}`}
                icon={AlertTriangle}
                tone="red"
              />
            </div>

            {/* Quick Links */}
            <div className="flex flex-wrap gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
              <Button to={ROUTES.ADMIN_CREATE_PURCHASE} variant="primary" size="sm">
                New Purchase Order
              </Button>
              <Button to={ROUTES.ADMIN_GOODS_RECEIPTS} variant="outline" size="sm">
                Receive Goods (GRN)
              </Button>
              <Button to={ROUTES.ADMIN_QUOTATIONS} variant="outline" size="sm">
                Review Quotations
              </Button>
              <Button to={ROUTES.ADMIN_PAYMENTS} variant="outline" size="sm">
                Record Manual Payment
              </Button>
              <Button to={ROUTES.ADMIN_PROFIT_LOSS} variant="outline" size="sm">
                Profit &amp; Loss Statement
              </Button>
            </div>

            {/* Charts */}
            <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs lg:col-span-2">
                <h2 className="font-display text-base font-bold text-dark">
                  Daily Sales, Purchases &amp; Gross Profit Trend
                </h2>
                <p className="mb-4 text-xs text-muted">
                  Recognized delivered revenue, supplier GRN purchases, and gross profit across {fromDate} – {toDate}
                </p>
                <div className="h-72 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={data?.trends || []}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                      <YAxis tick={{ fontSize: 11 }} />
                      <Tooltip formatter={(val) => formatCurrency(val)} />
                      <Legend />
                      <Area type="monotone" dataKey="sales" name="Net Sales" stroke="#166534" fill="#DCFCE7" />
                      <Area type="monotone" dataKey="purchases" name="Purchases" stroke="#F59E0B" fill="#FEF3C7" />
                      <Area type="monotone" dataKey="grossProfit" name="Gross Profit" stroke="#22C55E" fill="#BBF7D0" />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <h2 className="font-display text-base font-bold text-dark">
                  Operating Expense Distribution
                </h2>
                <p className="mb-4 text-xs text-muted">Approved business operating costs by category</p>
                {(data?.expenseDistribution || []).length === 0 ? (
                  <div className="flex h-60 items-center justify-center text-xs text-muted">
                    No approved operating expenses in this period.
                  </div>
                ) : (
                  <div className="h-72 w-full">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={data.expenseDistribution}
                          dataKey="amount"
                          nameKey="label"
                          cx="50%"
                          cy="50%"
                          outerRadius={85}
                          label={({ label }) => label}
                        >
                          {data.expenseDistribution.map((entry, idx) => (
                            <Cell key={entry.label} fill={CHART_COLORS[idx % CHART_COLORS.length]} />
                          ))}
                        </Pie>
                        <Tooltip formatter={(val) => formatCurrency(val)} />
                      </PieChart>
                    </ResponsiveContainer>
                  </div>
                )}
              </div>
            </div>

            {/* Top Profitable Vegetables */}
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
              <div className="mb-4 flex items-center justify-between">
                <div>
                  <h2 className="font-display text-base font-bold text-dark">
                    Top Profitable Vegetables
                  </h2>
                  <p className="text-xs text-muted">
                    Product-level recognized sales, COGS, and gross margin
                  </p>
                </div>
                <Clock className="h-4 w-4 text-muted" />
              </div>

              {(data?.topProfitableVegetables || []).length === 0 ? (
                <p className="py-6 text-center text-xs text-muted">
                  No delivered product sales recorded in this date window yet.
                </p>
              ) : (
                <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
                  <div className="h-64 w-full">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={data.topProfitableVegetables.slice(0, 8)}>
                        <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                        <XAxis dataKey="productName" tick={{ fontSize: 10 }} />
                        <YAxis tick={{ fontSize: 11 }} />
                        <Tooltip formatter={(val) => formatCurrency(val)} />
                        <Legend />
                        <Bar dataKey="recognizedRevenue" name="Revenue" fill="#166534" radius={[4, 4, 0, 0]} />
                        <Bar dataKey="grossProfit" name="Gross Profit" fill="#22C55E" radius={[4, 4, 0, 0]} />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>

                  <div className="overflow-x-auto">
                    <table className="min-w-full divide-y divide-gray-200 text-xs">
                      <thead className="bg-surface text-left font-semibold text-muted">
                        <tr>
                          <th className="px-3 py-2">Vegetable</th>
                          <th className="px-3 py-2 text-right">Qty Sold</th>
                          <th className="px-3 py-2 text-right">Revenue</th>
                          <th className="px-3 py-2 text-right">COGS</th>
                          <th className="px-3 py-2 text-right">Gross Profit</th>
                          <th className="px-3 py-2 text-right">Margin %</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-gray-100">
                        {data.topProfitableVegetables.map((row) => (
                          <tr key={row.productId}>
                            <td className="px-3 py-2 font-semibold text-dark">{row.productName}</td>
                            <td className="px-3 py-2 text-right">{row.soldQuantity}</td>
                            <td className="px-3 py-2 text-right">{formatCurrency(row.recognizedRevenue)}</td>
                            <td className="px-3 py-2 text-right text-muted">{formatCurrency(row.cogs)}</td>
                            <td className="px-3 py-2 text-right font-bold text-primary">
                              {formatCurrency(row.grossProfit)}
                            </td>
                            <td className="px-3 py-2 text-right font-semibold">
                              {row.grossMarginPercent}%
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </DashboardLayout>
  );
}
