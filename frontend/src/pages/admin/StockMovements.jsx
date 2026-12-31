import { useCallback, useEffect, useState } from 'react';
import { ArrowLeftRight, RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import EmptyState from '../../components/common/EmptyState';
import ErrorMessage from '../../components/common/ErrorMessage';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import Pagination from '../../components/common/Pagination';
import { useAuth } from '../../hooks/useAuth';
import { inventoryService } from '../../services/inventoryService';
import { formatQuantity } from '../../utils/currencyFormatter';

const MOVEMENT_TYPES = [
  '',
  'OPENING_STOCK',
  'STOCK_IN',
  'ADJUSTMENT_IN',
  'ADJUSTMENT_OUT',
  'WASTAGE',
  'DAMAGE',
  'EXPIRY',
  'RESERVATION',
  'RESERVATION_RELEASE',
];

export default function StockMovements() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [rows, setRows] = useState([]);
  const [movementType, setMovementType] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadMovements = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await inventoryService.listMovements('admin', {
        movementType: movementType || undefined,
        page,
        size: 20,
      });
      setRows(data?.content || []);
      setTotalPages(data?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load stock movement ledger.');
    } finally {
      setLoading(false);
    }
  }, [movementType, page]);

  useEffect(() => {
    loadMovements();
  }, [loadMovements]);

  return (
    <DashboardLayout
      title="Immutable Stock Movement Ledger"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Inventory' }, { label: 'Stock Movements' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <select
            value={movementType}
            onChange={(e) => {
              setMovementType(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Movement Types</option>
            {MOVEMENT_TYPES.filter(Boolean).map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
          <Button variant="outline" size="sm" onClick={loadMovements}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
        </div>

        {error && <ErrorMessage message={error} onRetry={loadMovements} />}

        {loading ? (
          <LoadingSpinner label="Loading stock movements..." />
        ) : rows.length === 0 ? (
          <EmptyState
            icon={ArrowLeftRight}
            title="No stock movements recorded"
            description="Receive or adjust a stock batch to create an auditable movement record."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-100 text-left text-sm">
              <thead className="bg-mint-bg/60 text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-4 py-3">Timestamp</th>
                  <th className="px-4 py-3">Product</th>
                  <th className="px-4 py-3">Batch</th>
                  <th className="px-4 py-3">Type</th>
                  <th className="px-4 py-3">Quantity</th>
                  <th className="px-4 py-3">Before → After</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3">By</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {rows.map((m) => (
                  <tr key={m.id} className="hover:bg-surface/60">
                    <td className="px-4 py-3 text-xs text-muted">
                      {new Date(m.createdAt).toLocaleString()}
                    </td>
                    <td className="px-4 py-3 font-semibold text-dark">{m.productName}</td>
                    <td className="px-4 py-3 font-mono text-xs">{m.batchNumber}</td>
                    <td className="px-4 py-3 text-xs font-semibold text-primary">{m.movementType}</td>
                    <td className="px-4 py-3 font-semibold">{formatQuantity(m.quantity, m.unit)}</td>
                    <td className="px-4 py-3 text-xs">
                      {m.stockBefore ?? '-'} → {m.stockAfter ?? '-'}
                    </td>
                    <td className="px-4 py-3 text-xs text-muted">{m.reason || m.remarks || '-'}</td>
                    <td className="px-4 py-3 text-xs text-dark">{m.performedByName}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />
      </div>
    </DashboardLayout>
  );
}
