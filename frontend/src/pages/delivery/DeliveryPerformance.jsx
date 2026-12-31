import { useEffect, useState } from 'react';
import { Award, IndianRupee, Truck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function DeliveryPerformance() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    analyticsService
      .getDeliverySelfPerformance()
      .then(setData)
      .catch((err) => setError(err?.message || 'Unable to load delivery partner performance metrics.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <DashboardLayout
      title="My Delivery Performance & COD Summary"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Delivery' }, { label: 'My Performance' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Computing delivery SLA & COD metrics..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : data ? (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard title="Completed Deliveries" value={`${data.completedDeliveries} / ${data.assignedDeliveries}`} subtitle={`Failed: ${data.failedDeliveries}`} icon={Truck} />
          <StatCard title="On-Time SLA Rate" value={`${data.onTimeRatePct}%`} subtitle={`OTP Verified: ${data.otpVerifiedPct}%`} icon={Award} />
          <StatCard title="Total COD Collected" value={formatCurrency(data.codCollectedTotal)} subtitle={`Settled: ${formatCurrency(data.codSettledTotal)}`} icon={IndianRupee} />
          <StatCard title="Pending COD Settlement" value={formatCurrency(data.codPendingTotal)} tone={Number(data.codPendingTotal) > 0 ? 'amber' : 'green'} icon={IndianRupee} />
        </div>
      ) : null}
    </DashboardLayout>
  );
}
