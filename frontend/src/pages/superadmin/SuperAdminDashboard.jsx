import { useEffect, useState } from 'react';
import { Clock, ScrollText, ShieldCheck, Sprout, Truck, UserCheck, Users } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { SUPER_ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { adminService } from '../../services/adminService';
import { ROUTES } from '../../constants/routes';

export default function SuperAdminDashboard() {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadStats = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await adminService.getSuperAdminDashboard();
      setStats(res.data);
    } catch (err) {
      setError(err?.message || 'Unable to load Super Admin dashboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadStats();
  }, []);

  return (
    <DashboardLayout
      title="Super Admin Dashboard"
      roleLabel="Super Admin"
      breadcrumbs={[{ label: 'Super Admin' }, { label: 'Dashboard' }]}
      navItems={SUPER_ADMIN_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading platform governance metrics..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadStats} />
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard title="Administrators" value={stats?.totalAdmins ?? 0} icon={ShieldCheck} />
            <StatCard title="Total Customers" value={stats?.totalCustomers ?? 0} icon={Users} />
            <StatCard
              title="Total Suppliers"
              value={stats?.totalSuppliers ?? 0}
              subtitle={`Pending: ${stats?.pendingSupplierApprovals ?? 0}`}
              icon={Sprout}
            />
            <StatCard
              title="Delivery Partners"
              value={stats?.totalDeliveryPartners ?? 0}
              subtitle={`Pending: ${stats?.pendingDeliveryApprovals ?? 0}`}
              icon={Truck}
            />
            <StatCard title="Active Users" value={stats?.activeUsers ?? 0} icon={UserCheck} />
            <StatCard
              title="Suspended Users"
              value={stats?.suspendedUsers ?? 0}
              icon={Clock}
              tone="red"
            />
            <StatCard
              title="Audit Log Events"
              value={stats?.totalAuditLogs ?? 0}
              icon={ScrollText}
              tone="amber"
            />
          </div>

          <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
            <h2 className="font-display text-lg font-bold text-dark">
              Platform Governance &amp; Administration
            </h2>
            <p className="mt-1 text-sm text-muted">
              Invite administrator accounts, review pending supplier/delivery verifications, and monitor security audit events.
            </p>
            <div className="mt-4 flex flex-wrap gap-3">
              <Button to={ROUTES.SUPER_ADMIN_ADMINS} variant="primary" size="sm">
                Manage Administrators
              </Button>
              <Button to={ROUTES.SUPER_ADMIN_AUDIT_LOGS} variant="outline" size="sm">
                View Security Audit Logs
              </Button>
              <Button to={ROUTES.ADMIN_SUPPLIERS} variant="ghost" size="sm">
                Supplier Approvals
              </Button>
            </div>
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
