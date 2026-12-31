import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ClipboardList, Eye, Search } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { SUPPLIER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { orderService } from '../../services/orderService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const FULFILLMENT_STATUSES = ['', 'PLACED', 'CONFIRMED', 'PACKED', 'READY_FOR_DISPATCH', 'DISPATCHED', 'DELIVERED', 'REJECTED', 'CANCELLED'];

export default function SupplierOrders() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [status, setStatus] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);

  const loadFulfillments = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await orderService.getSupplierOrders({
        status: status || undefined,
        search: search.trim() || undefined,
        page,
        size: 10,
      });
      setData(res);
    } catch (err) {
      setError(err?.message || 'Unable to load supplier wholesale orders.');
    } finally {
      setLoading(false);
    }
  }, [status, search, page]);

  useEffect(() => {
    loadFulfillments();
  }, [loadFulfillments]);

  return (
    <DashboardLayout
      title="Supplier Orders & Fulfillments"
      roleLabel="Supplier"
      breadcrumbs={[{ label: 'Supplier', to: ROUTES.SUPPLIER_DASHBOARD }, { label: 'Orders' }]}
      navItems={SUPPLIER_NAV}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="relative flex-1 min-w-[200px]">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search order #, fulfillment #, or buyer..."
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm focus:border-primary focus:outline-none"
            />
          </div>

          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Statuses</option>
            {FULFILLMENT_STATUSES.filter(Boolean).map((s) => (
              <option key={s} value={s}>
                {s.replace(/_/g, ' ')}
              </option>
            ))}
          </select>
        </div>

        {loading ? (
          <LoadingSpinner label="Loading assigned fulfillments..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={loadFulfillments} />
        ) : !data?.content?.length ? (
          <EmptyState
            icon={ClipboardList}
            title="No wholesale fulfillments assigned yet"
            description="Incoming customer orders for your approved vegetables will appear here automatically."
          />
        ) : (
          <div className="space-y-4">
            {data.content.map((f) => (
              <div
                key={f.id}
                className="flex flex-col justify-between gap-4 rounded-2xl border border-gray-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center"
              >
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <Link
                      to={`/supplier/orders/${f.id}`}
                      className="font-display text-base font-bold text-primary hover:underline"
                    >
                      {f.fulfillmentNumber}
                    </Link>
                    <OrderStatusBadge status={f.fulfillmentStatus} />
                  </div>
                  <p className="mt-1 text-xs text-muted">
                    Order #{f.orderNumber} · Buyer: {f.customerName} · {(f.items || []).length} line items
                  </p>
                </div>

                <div className="flex items-center gap-4">
                  <div className="text-right">
                    <p className="text-xs text-muted">Fulfillment Value</p>
                    <p className="font-display text-lg font-bold text-dark">{formatCurrency(f.subtotal)}</p>
                  </div>
                  <Link
                    to={`/supplier/orders/${f.id}`}
                    className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
                  >
                    <Eye className="h-3.5 w-3.5" />
                    Process
                  </Link>
                </div>
              </div>
            ))}
          </div>
        )}

        {data?.totalPages > 1 && (
          <Pagination page={data.page} totalPages={data.totalPages} onPageChange={setPage} />
        )}
      </div>
    </DashboardLayout>
  );
}
