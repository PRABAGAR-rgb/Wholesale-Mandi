import { useEffect, useState } from 'react';
import { BarChart3, IndianRupee, ShoppingBag } from 'lucide-react';
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function PurchaseAnalytics() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    analyticsService
      .getCustomerSelfAnalytics()
      .then(setData)
      .catch((err) => setError(err?.message || 'Unable to load purchase analytics.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <DashboardLayout
      title="My Wholesale Purchase Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Customer' }, { label: 'Purchase Analytics' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Analyzing your wholesale vegetable purchases..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : data ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard title="Total Orders" value={data.totalOrders} subtitle={`Avg Order: ${formatCurrency(data.averageOrderValue)}`} icon={ShoppingBag} />
            <StatCard title="Total Spend" value={formatCurrency(data.totalSpend)} subtitle={`Volume: ${Number(data.totalVolumeKg).toFixed(1)} kg`} icon={IndianRupee} />
            <StatCard title="Estimated Bulk Savings" value={formatCurrency(data.bulkSavingsEstimated)} tone="green" icon={BarChart3} />
            <StatCard title="Available Credit" value={formatCurrency(data.availableCredit)} subtitle={`Limit: ${formatCurrency(data.creditLimit)}`} icon={IndianRupee} />
          </div>

          <div className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
            <h3 className="mb-4 font-display text-base font-bold text-dark">Purchase Spend History</h3>
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={data.monthlySpendTrend || []}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Area type="monotone" dataKey="netSales" name="Spend (INR)" stroke="#166534" fill="#DCFCE7" />
                </AreaChart>
              </ResponsiveContainer>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
