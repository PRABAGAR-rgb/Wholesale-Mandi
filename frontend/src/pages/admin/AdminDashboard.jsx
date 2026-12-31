import { useEffect, useState } from 'react';
import { Clock, ShieldAlert, Sprout, Truck, UserCheck, Users } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { adminService } from '../../services/adminService';
import { ROUTES } from '../../constants/routes';

export default function AdminDashboard() {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadStats = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await adminService.getAdminDashboard();
      setStats(res.data);
    } catch (err) {
      setError(err?.message || 'Unable to load admin statistics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadStats();
  }, []);

  return (
    <DashboardLayout
      title="Admin Dashboard"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin' }, { label: 'Dashboard' }]}
      navItems={ADMIN_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading platform metrics..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadStats} />
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard title="Total Customers" value={stats?.totalCustomers ?? 0} icon={Users} />
            <StatCard title="Total Suppliers" value={stats?.totalSuppliers ?? 0} icon={Sprout} />
            <StatCard
              title="Pending Suppliers"
              value={stats?.pendingSupplierApprovals ?? 0}
              icon={Clock}
              tone="amber"
            />
            <StatCard
              title="Delivery Partners"
              value={stats?.totalDeliveryPartners ?? 0}
              subtitle={`Pending approvals: ${stats?.pendingDeliveryApprovals ?? 0}`}
              icon={Truck}
            />
            <StatCard title="Active Users" value={stats?.activeUsers ?? 0} icon={UserCheck} />
            <StatCard
              title="Suspended Users"
              value={stats?.suspendedUsers ?? 0}
              icon={ShieldAlert}
              tone="red"
            />
          </div>

          <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
            <h2 className="font-display text-lg font-bold text-dark">
              Operations, Catalog &amp; Verification Queues
            </h2>
            <p className="mt-1 text-sm text-muted">
              Review supplier/delivery verifications, approve vegetable listings, manage wholesale daily prices, and monitor stock batches.
            </p>
            <div className="mt-4 flex flex-wrap gap-3">
              <Button to={ROUTES.ADMIN_BUSINESS_DASHBOARD} variant="primary" size="sm">
                Business ERP Overview
              </Button>
              <Button to={ROUTES.ADMIN_PURCHASES} variant="outline" size="sm">
                Purchase Orders
              </Button>
              <Button to={ROUTES.ADMIN_QUOTATIONS} variant="outline" size="sm">
                Bulk Quotations
              </Button>
              <Button to={ROUTES.ADMIN_PAYMENTS} variant="outline" size="sm">
                Payments &amp; Aging
              </Button>
              <Button to={ROUTES.ADMIN_PROFIT_LOSS} variant="outline" size="sm">
                P&amp;L Reports
              </Button>
              <Button to={ROUTES.ADMIN_PRODUCT_APPROVALS} variant="ghost" size="sm">
                Product Approvals
              </Button>
              <Button to={ROUTES.ADMIN_INVENTORY} variant="ghost" size="sm">
                Inventory Dashboard
              </Button>
              <Button to={ROUTES.ADMIN_SUPPLIERS} variant="ghost" size="sm">
                Supplier Approvals
              </Button>
              <Button to={ROUTES.ADMIN_USERS} variant="ghost" size="sm">
                Manage Users
              </Button>
            </div>
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
