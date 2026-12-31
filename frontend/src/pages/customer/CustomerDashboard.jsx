import { useEffect, useState } from 'react';
import { Bell, Building2, CheckCircle2, MapPin, ShoppingBag } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { userService } from '../../services/userService';
import { ROUTES } from '../../constants/routes';
import ProfileAvatar from '../../components/profile/ProfileAvatar';

export default function CustomerDashboard() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await userService.getCustomerDashboard();
      setData(res.data);
    } catch (err) {
      setError(err?.message || 'Unable to load customer dashboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  return (
    <DashboardLayout
      title="Customer Dashboard"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer' }, { label: 'Dashboard' }]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading customer workspace..." />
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
                  {data?.businessProfile?.businessName} · {data?.businessProfile?.businessType}
                </p>
              </div>
            </div>
            <Button to={ROUTES.PRODUCTS} variant="primary" size="sm">
              <ShoppingBag className="h-4 w-4" aria-hidden="true" />
              Browse Vegetables
            </Button>
          </div>

          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              title="Account Status"
              value={data?.user?.accountStatus || 'ACTIVE'}
              subtitle={data?.user?.emailVerified ? 'Email verified' : 'Verification pending'}
              icon={CheckCircle2}
            />
            <StatCard
              title="Business Profile"
              value={data?.businessProfile?.businessType || 'N/A'}
              subtitle={data?.businessProfile?.gstNumber ? `GST: ${data.businessProfile.gstNumber}` : 'No GST recorded'}
              icon={Building2}
            />
            <StatCard
              title="Saved Addresses"
              value={data?.savedAddressCount ?? 0}
              subtitle="Warehouse & delivery locations"
              icon={MapPin}
            />
            <StatCard
              title="Unread Notifications"
              value={data?.unreadNotifications ?? 0}
              subtitle="Account & security updates"
              icon={Bell}
              tone="amber"
            />
          </div>

          <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
            <h3 className="font-display text-base font-bold text-dark">
              Wholesale Purchasing Workspace
            </h3>
            <p className="mt-1 text-sm text-muted">
              Active orders: <strong>{data?.activeOrdersCount ?? 0}</strong> · Total placed orders:{' '}
              <strong>{data?.totalOrdersCount ?? 0}</strong>. Manage your persistent wholesale cart, Cash on Delivery checkout, saved wishlist, and order tracking below.
            </p>
            <div className="mt-4 flex flex-wrap gap-3">
              <Button to={ROUTES.CUSTOMER_ORDERS} variant="primary" size="sm">
                My Orders ({data?.totalOrdersCount ?? 0})
              </Button>
              <Button to={ROUTES.CUSTOMER_INVOICES} variant="outline" size="sm">
                My Invoices
              </Button>
              <Button to={ROUTES.CUSTOMER_REQUEST_QUOTATION} variant="outline" size="sm">
                Request Bulk Quote
              </Button>
              <Button to={ROUTES.CUSTOMER_QUOTATIONS} variant="outline" size="sm">
                My Quotations
              </Button>
              <Button to={ROUTES.CUSTOMER_CREDIT} variant="outline" size="sm">
                Credit &amp; Ledger
              </Button>
              <Button to={ROUTES.CUSTOMER_RETURNS} variant="outline" size="sm">
                Returns &amp; Refunds
              </Button>
              <Button to={ROUTES.CUSTOMER_PURCHASE_ANALYTICS} variant="ghost" size="sm">
                Purchase Analytics
              </Button>
              <Button to={ROUTES.CUSTOMER_RECOMMENDATIONS} variant="ghost" size="sm">
                Recommendations
              </Button>
              <Button to={ROUTES.CART} variant="ghost" size="sm">
                Wholesale Cart
              </Button>
              <Button to={ROUTES.WISHLIST} variant="ghost" size="sm">
                Wishlist
              </Button>
              <Button to={ROUTES.PROFILE_ADDRESSES} variant="ghost" size="sm">
                My Addresses
              </Button>
            </div>
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
