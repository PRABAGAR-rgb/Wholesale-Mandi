import { useEffect, useState } from 'react';
import { Award } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SupplierPerformance() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [perf, setPerf] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    erpService
      .getSupplierOwnPerformance()
      .then((res) => setPerf(res))
      .catch((err) => setError(err?.message || 'Unable to load supplier performance metrics.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <DashboardLayout
      title="My Supplier Performance Scorecard"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier', to: ROUTES.SUPPLIER_DASHBOARD }, { label: 'Performance' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Computing supplier scorecard..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : perf ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3 lg:grid-cols-4">
            <StatCard
              title="Total Purchase Orders"
              value={perf.totalPurchaseOrders}
              subtitle={`Completed: ${perf.completedPurchaseOrders}`}
              icon={Award}
            />
            <StatCard
              title="On-Time Delivery"
              value={`${perf.onTimeDeliveryPercentage}%`}
              subtitle={`Ordered Qty: ${perf.totalOrderedQuantity}`}
              icon={Award}
            />
            <StatCard
              title="Quality Rejection Rate"
              value={`${perf.rejectionPercentage}%`}
              subtitle={`Rejected Qty: ${perf.totalRejectedQuantity}`}
              tone={Number(perf.rejectionPercentage) > 10 ? 'red' : 'green'}
              icon={Award}
            />
            <StatCard
              title="Accepted Supply Value"
              value={formatCurrency(perf.totalAcceptedPurchaseValue)}
              subtitle={`Balance Due: ${formatCurrency(perf.outstandingPayable)}`}
              icon={Award}
            />
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
