import { useCallback, useEffect, useState } from 'react';
import { FileSpreadsheet } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function SupplierPurchaseOrders() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [orders, setOrders] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await erpService.getSupplierPurchases({ page, size: 15 });
      setOrders(res?.content || []);
      setTotalPages(res?.totalPages || 0);
      setTotalElements(res?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier purchase orders.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return (
    <DashboardLayout
      title="My Purchase Orders"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier', to: ROUTES.SUPPLIER_DASHBOARD }, { label: 'Purchase Orders' }]}
      navItems={navItems}
    >
      {error && <ErrorMessage message={error} onRetry={loadData} />}
      {loading ? (
        <LoadingSpinner label="Loading purchase orders..." />
      ) : orders.length === 0 ? (
        <EmptyState icon={FileSpreadsheet} title="No purchase orders yet" description="Approved purchase orders assigned to your farm or wholesale account appear here." />
      ) : (
        <div className="space-y-4">
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">PO Number</th>
                  <th className="px-4 py-3">Purchase Date</th>
                  <th className="px-4 py-3">Expected Delivery</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Payment</th>
                  <th className="px-4 py-3 text-right">Order Value</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {orders.map((po) => (
                  <tr key={po.id}>
                    <td className="px-4 py-3 font-bold text-primary">{po.poNumber}</td>
                    <td className="px-4 py-3 text-xs text-muted">{po.purchaseDate}</td>
                    <td className="px-4 py-3 text-xs text-muted">{po.expectedDeliveryDate || '—'}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {String(po.purchaseStatus).replace(/_/g, ' ')}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold">{po.paymentStatus}</td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(po.grandTotal)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
        </div>
      )}
    </DashboardLayout>
  );
}
