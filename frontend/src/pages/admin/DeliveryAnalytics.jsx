import { useEffect, useState } from 'react';
import { Truck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import AnalyticsToolbar from '../../components/analytics/AnalyticsToolbar';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function DeliveryAnalytics() {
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
      setData(await analyticsService.getDeliveryAnalytics(fromDate && toDate ? { fromDate, toDate } : {}));
    } catch (err) {
      setError(err?.message || 'Unable to load delivery SLA & COD analytics.');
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
      title="Delivery SLA & COD Settlement Analytics"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Deliveries' }]}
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
          <LoadingSpinner label="Calculating delivery partner SLA & COD exposure..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Deliveries Completed" value={`${data.deliveredCount} / ${data.totalDeliveries}`} subtitle={`Failed: ${data.failedCount} · Active: ${data.inTransitCount}`} icon={Truck} />
              <StatCard title="On-Time Delivery Rate" value={`${data.onTimeRatePct}%`} subtitle={`OTP Verified: ${data.otpVerificationRatePct}%`} icon={Truck} />
              <StatCard title="Avg Delivery Time" value={`${data.avgDeliveryMinutes} min`} icon={Truck} />
              <StatCard title="Pending COD Settlement" value={formatCurrency(data.pendingCodSettlement)} subtitle={`Collected: ${formatCurrency(data.totalCodCollected)}`} tone={Number(data.pendingCodSettlement) > 0 ? 'amber' : 'green'} icon={Truck} />
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Partner</th>
                    <th className="px-4 py-3">Vehicle</th>
                    <th className="px-4 py-3">Delivered</th>
                    <th className="px-4 py-3">Failed</th>
                    <th className="px-4 py-3">On-Time SLA</th>
                    <th className="px-4 py-3">Avg Mins</th>
                    <th className="px-4 py-3">Pending COD</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(data.partnerStats || []).map((p) => (
                    <tr key={p.partnerId} className="hover:bg-gray-50">
                      <td className="px-4 py-3 font-medium">{p.partnerName}</td>
                      <td className="px-4 py-3">{p.vehicleType}</td>
                      <td className="px-4 py-3">{p.deliveredCount}</td>
                      <td className="px-4 py-3 text-red-600">{p.failedCount}</td>
                      <td className="px-4 py-3 font-semibold text-emerald-800">{p.onTimeRatePct}%</td>
                      <td className="px-4 py-3">{p.avgMinutes}</td>
                      <td className="px-4 py-3 font-semibold">{formatCurrency(p.codPendingAmount)}</td>
                    </tr>
                  ))}
                  {(!data.partnerStats || data.partnerStats.length === 0) && (
                    <tr><td colSpan={7} className="px-4 py-6 text-center text-gray-500">No partner delivery metrics in selected date range.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
