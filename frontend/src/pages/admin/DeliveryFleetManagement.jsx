import { useCallback, useEffect, useState } from 'react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';
import ProfileAvatar from '../../components/profile/ProfileAvatar';

export default function DeliveryFleetManagement() {
  const [partners, setPartners] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadPartners = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await deliveryOpsService.getPartners({ page, size: 20 });
      setPartners(res?.content || []);
      setTotalPages(res?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load delivery partners.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadPartners();
  }, [loadPartners]);

  const handleToggleActive = async (p) => {
    try {
      await deliveryOpsService.updateAdminPartnerProfile(p.profileId, { active: !p.active });
      setFeedback(`Updated operational status for ${p.fullName}.`);
      loadPartners();
    } catch (err) {
      setError(err?.message || 'Failed to update partner.');
    }
  };

  return (
    <DashboardLayout
      title="Delivery Partner Fleet"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Partner Fleet' }]}
      navItems={ADMIN_NAV}
    >
      {feedback && <div className="mb-4 rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
      {error && <ErrorMessage message={error} onRetry={loadPartners} />}
      {loading ? (
        <LoadingSpinner label="Loading fleet roster..." />
      ) : (
        <div className="space-y-4">
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Partner</th>
                  <th className="px-4 py-3">Vehicle &amp; Capacity</th>
                  <th className="px-4 py-3">Availability</th>
                  <th className="px-4 py-3 text-right">Active / Completed</th>
                  <th className="px-4 py-3 text-right">Unsettled COD</th>
                  <th className="px-4 py-3 text-right">Operational</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {partners.map((p) => (
                  <tr key={p.profileId}>
                    <td className="px-4 py-3 text-xs">
                      <div className="flex items-center gap-2.5">
                        <ProfileAvatar src={p.profileImageUrl} fullName={p.fullName} size="sm" />
                        <div>
                          <p className="font-bold text-dark">{p.fullName}</p>
                          <p className="text-muted">{p.phoneNumber} · {p.email}</p>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-semibold">{p.vehicleType} ({p.vehicleNumber})</p>
                      <p className="text-muted">Max {p.maxCapacityKg} kg · {p.serviceArea || 'All Zones'}</p>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-col gap-1">
                        <OrderStatusBadge status={p.availabilityStatus} />
                        <span className="text-[11px] text-muted">{p.verificationStatus}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-right text-xs font-semibold">
                      {p.activeDeliveriesCount} active / {p.completedDeliveriesCount} done
                    </td>
                    <td className="px-4 py-3 text-right font-bold text-amber-800">
                      {formatCurrency(p.unsettledCodAmount)}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => handleToggleActive(p)}
                        className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${
                          p.active ? 'bg-emerald-50 text-primary border border-emerald-200' : 'bg-gray-100 text-muted'
                        }`}
                      >
                        {p.active ? 'Active' : 'Disabled'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
        </div>
      )}
    </DashboardLayout>
  );
}
