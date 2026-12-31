import { useCallback, useEffect, useState } from 'react';
import { CreditCard, Receipt, Search, Users } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';
import ProfileAvatar from '../../components/profile/ProfileAvatar';

const SEGMENTS = [
  'RETAILER',
  'HOTEL',
  'RESTAURANT',
  'SUPERMARKET',
  'CATERER',
  'VEGETABLE_VENDOR',
  'VIP',
  'NEW',
  'OTHER',
];

export default function CustomerManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [customers, setCustomers] = useState([]);
  const [search, setSearch] = useState('');
  const [segment, setSegment] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadCustomers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await erpService.listCrmCustomers({
        search: search.trim() || undefined,
        segment: segment || undefined,
        page,
        size: 15,
      });
      setCustomers(data?.content || []);
      setTotalPages(data?.totalPages || 0);
      setTotalElements(data?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load customer CRM.');
    } finally {
      setLoading(false);
    }
  }, [search, segment, page]);

  useEffect(() => {
    loadCustomers();
  }, [loadCustomers]);

  const handleSegmentChange = async (customerId, nextSegment) => {
    setError('');
    setFeedback('');
    try {
      await erpService.updateCustomerSegment(customerId, nextSegment);
      setFeedback('Customer business segment updated.');
      await loadCustomers();
    } catch (err) {
      setError(err?.message || 'Unable to update segment.');
    }
  };

  return (
    <DashboardLayout
      title="Wholesale Customer CRM"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Customers' }, { label: 'Customer Directory' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="flex flex-wrap items-center gap-3 flex-1">
            <div className="relative min-w-[220px] flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
              <input
                type="search"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Search customer, business name, or email..."
                className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm"
              />
            </div>

            <select
              value={segment}
              onChange={(e) => {
                setSegment(e.target.value);
                setPage(0);
              }}
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
            >
              <option value="">All Business Segments</option>
              {SEGMENTS.map((seg) => (
                <option key={seg} value={seg}>
                  {seg.replace(/_/g, ' ')}
                </option>
              ))}
            </select>
          </div>

          <div className="flex gap-2">
            <Button to={ROUTES.ADMIN_CREDIT_MANAGEMENT} variant="outline" size="sm">
              <CreditCard className="h-4 w-4" /> Credit Management
            </Button>
            <Button to={ROUTES.ADMIN_CUSTOMER_LEDGER} variant="outline" size="sm">
              <Receipt className="h-4 w-4" /> Customer Ledgers
            </Button>
          </div>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadCustomers} />}

        {loading ? (
          <LoadingSpinner label="Loading wholesale customers..." />
        ) : customers.length === 0 ? (
          <EmptyState icon={Users} title="No customers matched" description="Wholesale buyers appear here with lifetime spend and credit summary." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Buyer / Business</th>
                  <th className="px-4 py-3">Segment</th>
                  <th className="px-4 py-3 text-right">Orders</th>
                  <th className="px-4 py-3 text-right">Recognized Spend</th>
                  <th className="px-4 py-3 text-right">Outstanding</th>
                  <th className="px-4 py-3">Credit Status</th>
                  <th className="px-4 py-3 text-right">Links</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {customers.map((c) => (
                  <tr key={c.customerId} className="hover:bg-mint-bg/30">
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2.5">
                        <ProfileAvatar src={c.profileImageUrl} fullName={c.fullName} size="sm" />
                        <div>
                          <p className="font-semibold text-dark">{c.businessName || c.fullName}</p>
                          <p className="text-xs text-muted">{c.fullName} · {c.email}</p>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <select
                        aria-label={`Segment for ${c.fullName}`}
                        value={c.customerSegment || 'OTHER'}
                        onChange={(e) => handleSegmentChange(c.customerId, e.target.value)}
                        className="rounded-lg border border-gray-200 px-2 py-1 text-xs"
                      >
                        {SEGMENTS.map((seg) => (
                          <option key={seg} value={seg}>{seg}</option>
                        ))}
                      </select>
                    </td>
                    <td className="px-4 py-3 text-right text-xs">
                      {c.completedOrders} / {c.totalOrders}
                    </td>
                    <td className="px-4 py-3 text-right font-semibold">{formatCurrency(c.totalRecognizedPurchases)}</td>
                    <td className="px-4 py-3 text-right font-bold text-dark">{formatCurrency(c.outstandingBalance)}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {c.creditStatus || 'NOT_APPROVED'} ({formatCurrency(c.creditLimit)})
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-2">
                        <Button to={`${ROUTES.ADMIN_CUSTOMER_LEDGER}?customerId=${c.customerId}`} variant="ghost" size="sm">
                          Ledger
                        </Button>
                        <Button to={`${ROUTES.ADMIN_CREDIT_MANAGEMENT}?customerId=${c.customerId}`} variant="outline" size="sm">
                          Credit
                        </Button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
      </div>
    </DashboardLayout>
  );
}
