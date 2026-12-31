import { useCallback, useEffect, useMemo, useState } from 'react';
import { BarChart3, Download, IndianRupee, PackageCheck, ShoppingBag, Truck } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { orderService } from '../../services/orderService';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function OrderReports() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadReport = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await orderService.getOrderReportAdmin();
      setReport(data);
    } catch (err) {
      setError(err?.message || 'Unable to generate wholesale order reports.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  const statusChartData = useMemo(() => {
    if (!report?.statusBreakdown) return [];
    return Object.entries(report.statusBreakdown).map(([status, count]) => ({
      status: status.replace(/_/g, ' '),
      count,
    }));
  }, [report]);

  const handleDownloadCsv = async () => {
    try {
      const blob = await orderService.downloadOrderReportCsvAdmin();
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'freshbulk-orders-report.csv';
      a.click();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.message || 'Unable to export orders CSV.');
    }
  };

  return (
    <DashboardLayout
      title="Wholesale Order Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Order Reports' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex justify-end">
          <button
            type="button"
            onClick={handleDownloadCsv}
            className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
          >
            <Download className="h-4 w-4" aria-hidden="true" />
            Export Orders CSV
          </button>
        </div>

        {loading ? (
          <LoadingSpinner label="Calculating order KPIs..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={loadReport} />
        ) : report ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Active & Completed Orders" value={report.activeOrders} subtitle={`Total placed: ${report.totalOrders}`} icon={ShoppingBag} />
              <StatCard title="Gross Order Value" value={formatCurrency(report.grossOrderValue)} subtitle={`Wholesale savings: ${formatCurrency(report.totalWholesaleDiscounts)}`} icon={IndianRupee} />
              <StatCard title="COD Collected" value={formatCurrency(report.codCollectedAmount)} subtitle={`Pending COD: ${formatCurrency(report.codPendingAmount)}`} icon={PackageCheck} />
              <StatCard title="Dispatched / Delivered" value={report.dispatchedOrders + report.deliveredOrders} subtitle={`Cancelled: ${report.cancelledOrders}`} icon={Truck} tone="amber" />
            </div>

            {statusChartData.length > 0 && (
              <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
                <h2 className="inline-flex items-center gap-2 font-display text-base font-bold text-dark">
                  <BarChart3 className="h-5 w-5 text-primary" />
                  Order Status Distribution
                </h2>
                <div className="mt-4 h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={statusChartData}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis dataKey="status" tick={{ fontSize: 11 }} />
                      <YAxis allowDecimals={false} />
                      <Tooltip />
                      <Bar dataKey="count" fill="#166534" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <h3 className="font-display text-base font-bold text-dark">Top Ordered Vegetables</h3>
                <div className="mt-3 divide-y divide-gray-100 text-sm">
                  {(report.topProducts || []).map((p) => (
                    <div key={p.productId} className="flex items-center justify-between py-2.5">
                      <div>
                        <p className="font-semibold text-dark">{p.productName}</p>
                        <p className="text-xs text-muted">{p.sku} · Qty: {p.totalQuantity}</p>
                      </div>
                      <span className="font-bold text-primary">{formatCurrency(p.totalRevenue)}</span>
                    </div>
                  ))}
                </div>
              </div>

              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <h3 className="font-display text-base font-bold text-dark">Supplier Fulfillment Volume</h3>
                <div className="mt-3 divide-y divide-gray-100 text-sm">
                  {(report.supplierBreakdown || []).map((s) => (
                    <div key={s.supplierId} className="flex items-center justify-between py-2.5">
                      <div>
                        <p className="font-semibold text-dark">{s.supplierName}</p>
                        <p className="text-xs text-muted">
                          {s.fulfillmentCount} fulfillments ({s.dispatchedOrDeliveredCount} dispatched/delivered)
                        </p>
                      </div>
                      <span className="font-bold text-primary">{formatCurrency(s.totalSubtotal)}</span>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
