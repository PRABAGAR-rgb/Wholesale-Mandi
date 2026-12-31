import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Eye, MapPin, PackageCheck, Truck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { DELIVERY_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import ExportDeliveryReportButton from '../../components/delivery/ExportDeliveryReportButton';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const ACTIVE_STATUSES = new Set([
  'PENDING_ASSIGNMENT',
  'ASSIGNED',
  'ACCEPTED',
  'READY_FOR_PICKUP',
  'PICKED_UP',
  'IN_TRANSIT',
  'OUT_FOR_DELIVERY',
  'ARRIVED',
  'RESCHEDULED',
]);

export default function MyAssignments({ historyOnly = false }) {
  const [deliveries, setDeliveries] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDeliveries = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await deliveryOpsService.getMyDeliveries({ page, size: 20 });
      const rows = res?.content || [];
      setDeliveries(
        historyOnly
          ? rows.filter((d) => !ACTIVE_STATUSES.has(d.deliveryStatus))
          : rows.filter((d) => ACTIVE_STATUSES.has(d.deliveryStatus))
      );
      setTotalPages(res?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load assigned wholesale deliveries.');
    } finally {
      setLoading(false);
    }
  }, [page, historyOnly]);

  useEffect(() => {
    loadDeliveries();
  }, [loadDeliveries]);

  return (
    <DashboardLayout
      title={historyOnly ? 'Delivery History' : 'My Active Assignments'}
      roleLabel="Delivery Partner"
      breadcrumbs={[
        { label: 'Delivery', to: ROUTES.DELIVERY_DASHBOARD },
        { label: historyOnly ? 'History' : 'My Assignments' },
      ]}
      navItems={DELIVERY_NAV}
    >
      <div className="space-y-5">
        {historyOnly && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white px-5 py-3.5 shadow-xs">
            <div>
              <h2 className="font-display text-sm font-bold text-dark">Completed &amp; Closed Delivery Records</h2>
              <p className="text-xs text-muted">Export your complete delivery history in PDF, Excel (.xlsx), or CSV.</p>
            </div>
            <ExportDeliveryReportButton onError={setError} />
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadDeliveries} />}
        {loading ? (
          <LoadingSpinner label="Loading wholesale deliveries..." />
        ) : deliveries.length === 0 ? (
          <EmptyState
            icon={historyOnly ? PackageCheck : Truck}
            title={historyOnly ? 'No completed or closed deliveries yet' : 'No active deliveries assigned right now'}
            description="When an administrator assigns wholesale orders to your vehicle, they will appear here immediately."
          />
        ) : (
          <div className="space-y-4">
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {deliveries.map((d) => (
                <div
                  key={d.id}
                  className="flex flex-col justify-between rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4"
                >
                  <div>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <p className="font-mono text-xs font-semibold text-primary">{d.trackingNumber}</p>
                        <h3 className="font-display text-base font-bold text-dark">Order {d.orderNumber}</h3>
                      </div>
                      <OrderStatusBadge status={d.deliveryStatus} />
                    </div>
                    <p className="mt-2 text-xs text-muted">
                      Buyer: <strong className="text-dark">{d.customerBusinessName || d.customerName}</strong> · {d.customerPhone || 'N/A'}
                    </p>
                    <p className="mt-1 inline-flex items-start gap-1 text-xs text-muted">
                      <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-primary" />
                      <span>{d.deliveryZoneName || 'Wholesale Zone'} · {d.deliverySlotLabel || 'Standard Slot'}</span>
                    </p>
                    <div className="mt-3 flex flex-wrap gap-3 text-xs">
                      <span className="rounded-lg bg-surface px-2.5 py-1 font-semibold text-dark">
                        Weight: {d.totalPackageWeightKg} kg
                      </span>
                      {Number(d.codExpectedAmount || 0) > 0 && (
                        <span className="rounded-lg bg-amber-50 px-2.5 py-1 font-semibold text-amber-800">
                          COD Due: {formatCurrency(d.codExpectedAmount)}
                        </span>
                      )}
                    </div>
                  </div>
                  <div className="flex justify-end border-t border-gray-100 pt-3">
                    <Link
                      to={`/delivery/assignments/${d.id}`}
                      className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
                    >
                      <Eye className="h-3.5 w-3.5" /> Open Dispatch Console
                    </Link>
                  </div>
                </div>
              ))}
            </div>
            <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
