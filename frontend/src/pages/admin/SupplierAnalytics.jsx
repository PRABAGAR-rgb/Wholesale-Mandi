import { useEffect, useState } from 'react';
import { Award } from 'lucide-react';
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

export default function SupplierAnalytics() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async (persistScores = false) => {
    setLoading(true);
    setError('');
    try {
      const params = { ...(fromDate && toDate ? { fromDate, toDate } : {}), persistScores };
      setData(await analyticsService.getSupplierAnalytics(params));
    } catch (err) {
      setError(err?.message || 'Unable to load supplier scorecards.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(false);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <DashboardLayout
      title="Supplier Performance Scorecards"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Suppliers' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <AnalyticsToolbar
          fromDate={fromDate}
          toDate={toDate}
          onFromDateChange={setFromDate}
          onToDateChange={setToDate}
          onRefresh={() => load(false)}
          loading={loading}
          extraActions={
            <Button size="sm" variant="primary" onClick={() => load(true)} disabled={loading}>
              Save Scorecards
            </Button>
          }
        />

        {loading ? (
          <LoadingSpinner label="Evaluating supplier quality, SLA & fulfillment weights..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={() => load(false)} />
        ) : data ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
              <StatCard title="Approved Suppliers" value={data.totalApprovedSuppliers} subtitle={`POs: ${data.totalPurchaseOrders}`} icon={Award} />
              <StatCard title="Procurement Spend" value={formatCurrency(data.totalProcurementSpend)} icon={Award} />
              <StatCard title="Avg Quality Score" value={`${data.avgQualityScore}%`} icon={Award} />
              <StatCard title="Avg On-Time SLA" value={`${data.avgOnTimeDeliveryPct}%`} icon={Award} />
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Supplier</th>
                    <th className="px-4 py-3">Observations</th>
                    <th className="px-4 py-3">Quality (35%)</th>
                    <th className="px-4 py-3">Delivery (30%)</th>
                    <th className="px-4 py-3">Price (20%)</th>
                    <th className="px-4 py-3">Fulfillment (15%)</th>
                    <th className="px-4 py-3">Overall</th>
                    <th className="px-4 py-3">Tier</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(data.scorecards || []).map((s) => (
                    <tr key={s.supplierId} className="hover:bg-gray-50">
                      <td className="px-4 py-3 font-medium">{s.supplierName}</td>
                      <td className="px-4 py-3">{s.observationCount}</td>
                      <td className="px-4 py-3">{s.qualityScore}%</td>
                      <td className="px-4 py-3">{s.deliveryScore}%</td>
                      <td className="px-4 py-3">{s.priceScore}%</td>
                      <td className="px-4 py-3">{s.fulfillmentScore}%</td>
                      <td className="px-4 py-3 font-bold text-emerald-800">{s.weightedOverallScore}</td>
                      <td className="px-4 py-3">
                        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                          {s.performanceTier}
                        </span>
                      </td>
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
