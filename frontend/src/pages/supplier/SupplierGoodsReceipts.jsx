import { useCallback, useEffect, useState } from 'react';
import { PackageCheck } from 'lucide-react';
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

export default function SupplierGoodsReceipts() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [receipts, setReceipts] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await erpService.getSupplierGoodsReceipts({ page, size: 15 });
      setReceipts(res?.content || []);
      setTotalPages(res?.totalPages || 0);
      setTotalElements(res?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load goods receipt records.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return (
    <DashboardLayout
      title="My Goods Receipts & Quality Inspection"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Supplier', to: ROUTES.SUPPLIER_DASHBOARD }, { label: 'Goods Receipts' }]}
      navItems={navItems}
    >
      {error && <ErrorMessage message={error} onRetry={loadData} />}
      {loading ? (
        <LoadingSpinner label="Loading goods receipts..." />
      ) : receipts.length === 0 ? (
        <EmptyState icon={PackageCheck} title="No goods receipts yet" description="Mandi receiving inspections for your purchase orders appear here." />
      ) : (
        <div className="space-y-4">
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">GRN # / PO #</th>
                  <th className="px-4 py-3">Received Date</th>
                  <th className="px-4 py-3 text-right">Accepted Qty</th>
                  <th className="px-4 py-3 text-right">Rejected / Damaged</th>
                  <th className="px-4 py-3 text-right">Accepted Value</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {receipts.map((g) => (
                  <tr key={g.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-bold text-primary">{g.grnNumber}</p>
                      <p className="text-muted">{g.poNumber}</p>
                    </td>
                    <td className="px-4 py-3 text-xs text-muted">{g.receivedDate}</td>
                    <td className="px-4 py-3 text-right font-semibold text-primary">{g.totalAcceptedQuantity}</td>
                    <td className="px-4 py-3 text-right text-danger">{g.totalRejectedQuantity} / {g.totalDamagedQuantity}</td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(g.acceptedGoodsValue)}</td>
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
