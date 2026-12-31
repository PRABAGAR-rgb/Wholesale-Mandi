import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ClipboardList, Eye, RotateCcw, Search, Truck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { orderService } from '../../services/orderService';
import { useCart } from '../../hooks/useCart';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const STATUS_OPTIONS = [
  '',
  'PLACED',
  'CONFIRMED',
  'PACKED',
  'READY_FOR_DISPATCH',
  'DISPATCHED',
  'DELIVERED',
  'CANCELLED',
  'REJECTED',
  'EXPIRED',
];

export default function MyOrders() {
  const navigate = useNavigate();
  const { refreshServerCart } = useCart();

  const [ordersData, setOrdersData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [feedback, setFeedback] = useState('');

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await orderService.getMyOrders({
        status: status || undefined,
        search: search.trim() || undefined,
        page,
        size: 10,
      });
      setOrdersData(data);
    } catch (err) {
      setError(err?.message || 'Unable to load your wholesale orders.');
    } finally {
      setLoading(false);
    }
  }, [status, search, page]);

  useEffect(() => {
    loadOrders();
  }, [loadOrders]);

  const handleReorder = async (orderNumber) => {
    setFeedback('');
    try {
      const res = await orderService.reorder(orderNumber);
      await refreshServerCart();
      navigate(ROUTES.CART, {
        state: {
          reorderMessage: `Revalidated order ${res.sourceOrderNumber}: added ${res.addedCount}, adjusted ${res.adjustedCount}, skipped ${res.skippedCount}.`,
        },
      });
    } catch (err) {
      setFeedback(err?.message || 'Unable to reorder items.');
    }
  };

  return (
    <DashboardLayout
      title="My Wholesale Orders"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'My Orders' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="relative flex-1 min-w-[200px]">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search by order number (e.g. AWM-...)"
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm focus:border-primary focus:outline-none"
            />
          </div>

          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
          >
            <option value="">All Statuses</option>
            {STATUS_OPTIONS.filter(Boolean).map((s) => (
              <option key={s} value={s}>
                {s.replace(/_/g, ' ')}
              </option>
            ))}
          </select>
        </div>

        {feedback && (
          <div className="rounded-xl bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
            {feedback}
          </div>
        )}

        {loading ? (
          <LoadingSpinner label="Loading order history..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={loadOrders} />
        ) : !ordersData?.content?.length ? (
          <EmptyState
            icon={ClipboardList}
            title="No wholesale orders found"
            description="Orders placed from your wholesale cart will appear here with live tracking and reorder tools."
            action={
              <Link
                to={ROUTES.PRODUCTS}
                className="inline-flex items-center rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
              >
                Browse Wholesale Vegetables
              </Link>
            }
          />
        ) : (
          <>
            <div className="space-y-4">
              {ordersData.content.map((order) => (
                <div
                  key={order.id}
                  className="flex flex-col justify-between gap-4 rounded-2xl border border-gray-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center"
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <Link
                        to={`/orders/${encodeURIComponent(order.orderNumber)}`}
                        className="font-display text-lg font-bold text-primary hover:underline"
                      >
                        {order.orderNumber}
                      </Link>
                      <OrderStatusBadge status={order.orderStatus} />
                      <OrderStatusBadge status={order.paymentStatus} />
                    </div>
                    <p className="mt-1 text-xs text-muted">
                      Placed: {new Date(order.placedAt).toLocaleString()} · {order.itemCount} items ·{' '}
                      {String(order.deliveryMethod).replace(/_/g, ' ')} ·{' '}
                      {String(order.paymentMethod).replace(/_/g, ' ')}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-3">
                    <div className="text-left sm:text-right">
                      <p className="text-xs text-muted">Total Payable</p>
                      <p className="font-display text-lg font-bold text-dark">
                        {formatCurrency(order.totalAmount)}
                      </p>
                    </div>

                    <div className="flex flex-wrap gap-2">
                      <Link
                        to={`/orders/${encodeURIComponent(order.orderNumber)}`}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 px-3 py-2 text-xs font-semibold text-dark hover:border-primary"
                      >
                        <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                        Details
                      </Link>
                      <Link
                        to={`/orders/${encodeURIComponent(order.orderNumber)}/track`}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-3 py-2 text-xs font-semibold text-primary hover:bg-emerald-100"
                      >
                        <Truck className="h-3.5 w-3.5" aria-hidden="true" />
                        Track
                      </Link>
                      <button
                        type="button"
                        onClick={() => handleReorder(order.orderNumber)}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
                      >
                        <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
                        Reorder
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>

            {ordersData.totalPages > 1 && (
              <Pagination
                page={ordersData.page}
                totalPages={ordersData.totalPages}
                onPageChange={setPage}
              />
            )}
          </>
        )}
      </div>
    </DashboardLayout>
  );
}
