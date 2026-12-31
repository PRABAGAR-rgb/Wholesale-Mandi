import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  Bell,
  Boxes,
  CheckCircle2,
  Clock,
  Package,
  PlusCircle,
  Store,
  Tag,
} from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { userService } from '../../services/userService';
import { reportService } from '../../services/reportService';
import { ROUTES } from '../../constants/routes';
import { formatQuantity } from '../../utils/currencyFormatter';

export default function SupplierDashboard() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [data, setData] = useState(null);
  const [invMetrics, setInvMetrics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = async () => {
    setLoading(true);
    setError('');
    try {
      const [dashRes, reportRes] = await Promise.all([
        userService.getSupplierDashboard(),
        reportService.getInventoryDashboard('supplier').catch(() => null),
      ]);
      setData(dashRes.data);
      setInvMetrics(reportRes);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier dashboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  const sp = data?.supplierProfile;

  return (
    <DashboardLayout
      title="Supplier Dashboard"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier' }, { label: 'Dashboard' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading supplier dashboard..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadDashboard} />
      ) : (
        <div className="space-y-6">
          <div className="flex flex-col justify-between gap-4 rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm sm:flex-row sm:items-center">
            <div>
              <h2 className="font-display text-xl font-bold text-dark">
                {sp?.supplierName || data?.user?.fullName}
              </h2>
              <p className="mt-1 text-sm text-muted">
                {sp?.farmName ? `${sp.farmName} · ` : ''}
                {data?.user?.email}
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <Button to={ROUTES.SUPPLIER_ADD_PRODUCT} variant="primary" size="sm">
                <PlusCircle className="h-4 w-4" /> Add Product
              </Button>
              <Button to={ROUTES.PROFILE_EDIT} variant="outline" size="sm">
                <Store className="h-4 w-4" /> Edit Business Profile
              </Button>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              title="Own Products"
              value={invMetrics?.totalProducts ?? data?.productCount ?? 0}
              subtitle={`Active: ${invMetrics?.activeProducts ?? 0} · Rejected: ${invMetrics?.rejectedProducts ?? 0}`}
              icon={Package}
            />
            <StatCard
              title="Pending Approvals"
              value={invMetrics?.pendingApprovalProducts ?? 0}
              subtitle={`Drafts: ${invMetrics?.draftProducts ?? 0}`}
              icon={Clock}
              tone="amber"
            />
            <StatCard
              title="Low-Stock Alerts"
              value={invMetrics?.lowStockCount ?? 0}
              subtitle={`Out of stock: ${invMetrics?.outOfStockCount ?? 0}`}
              icon={AlertTriangle}
              tone="red"
            />
            <StatCard
              title="Notifications"
              value={data?.unreadNotifications ?? 0}
              subtitle={`Account: ${sp?.verificationStatus || 'APPROVED'}`}
              icon={Bell}
            />
          </div>

          <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
            <h3 className="font-display text-base font-bold text-dark">
              Supplier Product &amp; Inventory Operations
            </h3>
            <p className="mt-1 text-sm text-muted">
              Manage your vegetable listings, submit products for admin approval, receive fresh harvest batches, and update wholesale prices.
            </p>
            <div className="mt-4 flex flex-wrap gap-3">
              <Button to={ROUTES.SUPPLIER_ORDERS} variant="primary" size="sm">
                Supplier Orders ({data?.pendingOrdersCount ?? 0} pending)
              </Button>
              <Button to={ROUTES.SUPPLIER_PURCHASES} variant="outline" size="sm">
                Purchase Orders
              </Button>
              <Button to={ROUTES.SUPPLIER_LEDGER} variant="outline" size="sm">
                Account Ledger &amp; Payments
              </Button>
              <Button to={ROUTES.SUPPLIER_PERFORMANCE} variant="outline" size="sm">
                Performance Metrics
              </Button>
              <Button to={ROUTES.SUPPLIER_PRODUCTS} variant="outline" size="sm">
                <Package className="h-4 w-4" /> My Products
              </Button>
              <Button to={ROUTES.SUPPLIER_INVENTORY} variant="ghost" size="sm">
                <Boxes className="h-4 w-4" /> Receive Stock &amp; Batches
              </Button>
              <Button to={ROUTES.SUPPLIER_PRICES} variant="ghost" size="sm">
                <Tag className="h-4 w-4" /> Update Wholesale Prices
              </Button>
            </div>
          </div>

          {invMetrics?.recentMovements?.length > 0 && (
            <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
              <h3 className="mb-3 font-display text-base font-bold text-dark">
                Recent Own Stock Movements
              </h3>
              <div className="space-y-2 text-xs">
                {invMetrics.recentMovements.slice(0, 5).map((m) => (
                  <div
                    key={m.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-gray-100 bg-surface px-3 py-2"
                  >
                    <span>
                      <strong>{m.productName}</strong> ({m.batchNumber}) — {m.movementType}
                    </span>
                    <span className="font-semibold text-primary">
                      {formatQuantity(m.quantity, m.unit)}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}
    </DashboardLayout>
  );
}
