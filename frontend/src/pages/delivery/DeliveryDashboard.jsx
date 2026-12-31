import { useEffect, useState } from 'react';
import { Bell, CheckCircle2, IndianRupee, Truck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { DELIVERY_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { userService } from '../../services/userService';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';
import ProfileAvatar from '../../components/profile/ProfileAvatar';

export default function DeliveryDashboard() {
  const [data, setData] = useState(null);
  const [partnerStats, setPartnerStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [updatingAvail, setUpdatingAvail] = useState(false);
  const [error, setError] = useState('');

  const loadDashboard = async () => {
    setLoading(true);
    setError('');
    try {
      const [res, ops] = await Promise.all([
        userService.getDeliveryDashboard(),
        deliveryOpsService.getMyPartnerProfile().catch(() => null),
      ]);
      setData(res.data);
      setPartnerStats(ops);
    } catch (err) {
      setError(err?.message || 'Unable to load delivery dashboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  const handleToggleAvailability = async (status) => {
    setUpdatingAvail(true);
    try {
      const updated = await deliveryOpsService.updateMyPartnerProfile({ availabilityStatus: status });
      setPartnerStats(updated);
    } catch (err) {
      setError(err?.message || 'Unable to update availability.');
    } finally {
      setUpdatingAvail(false);
    }
  };

  const dp = data?.deliveryProfile;
  const activeAvail = partnerStats?.availabilityStatus || dp?.availabilityStatus || 'OFFLINE';

  return (
    <DashboardLayout
      title="Delivery Partner Dashboard"
      roleLabel="Delivery Partner"
      breadcrumbs={[{ label: 'Delivery' }, { label: 'Dashboard' }]}
      navItems={DELIVERY_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading delivery dashboard..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadDashboard} />
      ) : (
        <div className="space-y-6">
          <div className="flex flex-col justify-between gap-4 rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm sm:flex-row sm:items-center">
            <div className="flex items-center gap-3.5">
              <ProfileAvatar src={data?.user?.profileImageUrl} fullName={data?.user?.fullName} size="lg" />
              <div>
                <h2 className="font-display text-xl font-bold text-dark">
                  Welcome, {data?.user?.fullName}
                </h2>
                <p className="mt-1 text-sm text-muted">
                  Vehicle: {dp?.vehicleType} · {dp?.vehicleNumber} · Capacity: {partnerStats?.maxCapacityKg || 500} kg
                </p>
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {['AVAILABLE', 'OFFLINE', 'ON_LEAVE'].map((st) => (
                <button
                  key={st}
                  type="button"
                  disabled={updatingAvail}
                  onClick={() => handleToggleAvailability(st)}
                  className={`rounded-xl px-3 py-1.5 text-xs font-semibold border transition ${
                    activeAvail === st
                      ? 'border-primary bg-primary text-white'
                      : 'border-gray-200 bg-white text-dark hover:bg-gray-50'
                  }`}
                >
                  {st.replace('_', ' ')}
                </button>
              ))}
              <Button to={ROUTES.DELIVERY_ASSIGNMENTS} size="sm">
                My Assignments
              </Button>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              title="Active Assignments"
              value={partnerStats?.activeDeliveriesCount ?? 0}
              subtitle={`Completed: ${partnerStats?.completedDeliveriesCount ?? 0}`}
              icon={Truck}
            />
            <StatCard
              title="Unsettled COD Cash"
              value={formatCurrency(partnerStats?.unsettledCodAmount ?? 0)}
              subtitle="Handover pending with admin"
              icon={IndianRupee}
              tone="amber"
            />
            <StatCard
              title="Availability"
              value={activeAvail}
              subtitle={`${dp?.verificationStatus || 'APPROVED'} Partner`}
              icon={CheckCircle2}
            />
            <StatCard
              title="Unread Notifications"
              value={data?.unreadNotifications ?? 0}
              subtitle="Account & dispatch notices"
              icon={Bell}
            />
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
