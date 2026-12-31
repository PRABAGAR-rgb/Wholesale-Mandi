import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ClipboardList, Download, Eye, Search } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { orderService } from '../../services/orderService';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const ORDER_STATUSES = [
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

const PAYMENT_STATUSES = ['', 'PENDING', 'COLLECTED', 'PAID', 'CANCELLED'];
const PRIORITY_OPTIONS = ['', 'NORMAL', 'HIGH', 'URGENT'];

export default function OrderManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [ordersData, setOrdersData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [paymentStatus, setPaymentStatus] = useState('');
  const [priority, setPriority] = useState('');
  const [issueOnly, setIssueOnly] = useState(false);
  const [delayedOnly, setDelayedOnly] = useState(false);
  const [selectedIds, setSelectedIds] = useState([]);
  const [bulkStatus, setBulkStatus] = useState('CONFIRMED');
  const [bulkMessage, setBulkMessage] = useState('');
  const [page, setPage] = useState(0);

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await orderService.searchOrdersAdmin({
        status: status || undefined,
        paymentStatus: paymentStatus || undefined,
        priority: priority || undefined,
        issueFlag: issueOnly ? true : undefined,
        delayedOnly: delayedOnly || undefined,
        search: search.trim() || undefined,
        page,
        size: 15,
      });
      setOrdersData(data);
      setSelectedIds([]);
    } catch (err) {
      setError(err?.message || 'Unable to load wholesale orders.');
    } finally {
      setLoading(false);
    }
  }, [status, paymentStatus, priority, issueOnly, delayedOnly, search, page]);

  const handleBulkAction = async () => {
    if (!selectedIds.length) return;
    setBulkMessage('');
    setError('');
    try {
      const updated = await orderService.bulkUpdateOrderStatusAdmin({
        orderIds: selectedIds,
        targetStatus: bulkStatus,
        remarks: 'Bulk operational update via Admin Order Console',
      });
      setBulkMessage(`Updated ${updated?.length || selectedIds.length} orders to ${bulkStatus}.`);
      await loadOrders();
    } catch (err) {
      setError(err?.message || 'Bulk action failed. Verify valid status transitions.');
    }
  };

  const handleExportCsv = async () => {
    try {
      const blob = await orderService.downloadFilteredOrdersCsvAdmin({
        status: status || undefined,
        paymentStatus: paymentStatus || undefined,
        priority: priority || undefined,
        issueFlag: issueOnly ? true : undefined,
        delayedOnly: delayedOnly || undefined,
        search: search.trim() || undefined,
      });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'freshbulk-orders-filtered.csv';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.message || 'Unable to export orders CSV.');
    }
  };

  useEffect(() => {
    loadOrders();
  }, [loadOrders]);

  return (
    <DashboardLayout
      title="Order Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Orders' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="relative flex-1 min-w-[220px]">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search order #, buyer name, or email..."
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
            <option value="">All Order Statuses</option>
            {ORDER_STATUSES.filter(Boolean).map((s) => (
              <option key={s} value={s}>
                {s.replace(/_/g, ' ')}
              </option>
            ))}
          </select>

          <select
            value={paymentStatus}
            onChange={(e) => {
              setPaymentStatus(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Payment Statuses</option>
            {PAYMENT_STATUSES.filter(Boolean).map((p) => (
              <option key={p} value={p}>
                {p}
              </option>
            ))}
          </select>

          <select
            value={priority}
            onChange={(e) => {
              setPriority(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Priorities</option>
            {PRIORITY_OPTIONS.filter(Boolean).map((pr) => (
              <option key={pr} value={pr}>
                {pr} Priority
              </option>
            ))}
          </select>

          <label className="inline-flex items-center gap-1.5 text-xs font-medium text-dark">
            <input
              type="checkbox"
              checked={delayedOnly}
              onChange={(e) => {
                setDelayedOnly(e.target.checked);
                setPage(0);
              }}
              className="rounded border-gray-300 text-primary"
            />
            Delayed Only
          </label>

          <label className="inline-flex items-center gap-1.5 text-xs font-medium text-dark">
            <input
              type="checkbox"
              checked={issueOnly}
              onChange={(e) => {
                setIssueOnly(e.target.checked);
                setPage(0);
              }}
              className="rounded border-gray-300 text-primary"
            />
            Issue Flagged
          </label>

          <button
            type="button"
            onClick={handleExportCsv}
            className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 px-3 py-2 text-xs font-semibold text-dark hover:border-primary hover:text-primary"
          >
            <Download className="h-3.5 w-3.5" /> Export CSV
          </button>
        </div>

        {bulkMessage && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {bulkMessage}
          </div>
        )}

        {selectedIds.length > 0 && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-200 bg-mint-bg p-3">
            <span className="text-xs font-semibold text-primary">
              {selectedIds.length} order(s) selected for bulk action
            </span>
            <div className="flex items-center gap-2">
              <select
                value={bulkStatus}
                onChange={(e) => setBulkStatus(e.target.value)}
                className="rounded-xl border border-gray-200 bg-white px-3 py-1.5 text-xs"
              >
                <option value="CONFIRMED">Confirm Selected</option>
                <option value="PACKED">Mark Packed</option>
                <option value="READY_FOR_DISPATCH">Mark Ready for Dispatch</option>
                <option value="DISPATCHED">Mark Dispatched</option>
              </select>
              <button
                type="button"
                onClick={handleBulkAction}
                className="rounded-xl bg-primary px-3 py-1.5 text-xs font-semibold text-white hover:bg-primary-dark"
              >
                Apply Bulk Status
              </button>
            </div>
          </div>
        )}

        {loading ? (
          <LoadingSpinner label="Loading platform orders..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={loadOrders} />
        ) : !ordersData?.content?.length ? (
          <EmptyState
            icon={ClipboardList}
            title="No orders matched your filters"
            description="Customer Cash-on-Delivery and approved credit wholesale orders will appear here."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-3 py-3">
                    <input
                      type="checkbox"
                      aria-label="Select all orders"
                      checked={
                        ordersData.content.length > 0 &&
                        selectedIds.length === ordersData.content.length
                      }
                      onChange={(e) =>
                        setSelectedIds(
                          e.target.checked ? ordersData.content.map((o) => o.id) : []
                        )
                      }
                    />
                  </th>
                  <th className="px-4 py-3">Order #</th>
                  <th className="px-4 py-3">Customer</th>
                  <th className="px-4 py-3">Delivery</th>
                  <th className="px-4 py-3">Priority / Flags</th>
                  <th className="px-4 py-3">Order Status</th>
                  <th className="px-4 py-3">Payment</th>
                  <th className="px-4 py-3 text-right">Total</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {ordersData.content.map((order) => (
                  <tr key={order.id} className="hover:bg-mint-bg/30">
                    <td className="px-3 py-3">
                      <input
                        type="checkbox"
                        aria-label={`Select order ${order.orderNumber}`}
                        checked={selectedIds.includes(order.id)}
                        onChange={(e) =>
                          setSelectedIds((prev) =>
                            e.target.checked
                              ? [...prev, order.id]
                              : prev.filter((id) => id !== order.id)
                          )
                        }
                      />
                    </td>
                    <td className="px-4 py-3 font-bold text-primary">
                      <Link to={`/admin/orders/${order.id}`} className="hover:underline">
                        {order.orderNumber}
                      </Link>
                      <p className="text-[11px] font-normal text-muted">
                        {new Date(order.placedAt).toLocaleString()}
                      </p>
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-dark">{order.customerName}</p>
                      <p className="text-xs text-muted">{order.customerEmail}</p>
                    </td>
                    <td className="px-4 py-3 text-xs text-muted">
                      <p className="font-medium text-dark">{String(order.deliveryMethod).replace(/_/g, ' ')}</p>
                      {order.scheduledDeliveryDate && <p>{order.scheduledDeliveryDate}</p>}
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span className="inline-block rounded-full bg-surface px-2 py-0.5 font-semibold text-dark">
                        {order.priority || 'NORMAL'}
                      </span>
                      {order.delayed && (
                        <span className="ml-1 inline-block rounded-full bg-red-100 px-2 py-0.5 font-semibold text-danger">
                          DELAYED
                        </span>
                      )}
                      {order.issueFlag && (
                        <span className="ml-1 inline-block rounded-full bg-amber-100 px-2 py-0.5 font-semibold text-amber-800">
                          ISSUE
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <OrderStatusBadge status={order.orderStatus} />
                    </td>
                    <td className="px-4 py-3">
                      <OrderStatusBadge status={order.paymentStatus} />
                    </td>
                    <td className="px-4 py-3 text-right font-bold text-dark">
                      {formatCurrency(order.totalAmount)}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Link
                        to={`/admin/orders/${order.id}`}
                        className="inline-flex items-center gap-1 rounded-lg border border-gray-200 px-3 py-1.5 text-xs font-semibold text-dark hover:border-primary hover:text-primary"
                      >
                        <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                        Manage
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {ordersData?.totalPages > 1 && (
          <Pagination page={ordersData.page} totalPages={ordersData.totalPages} onPageChange={setPage} />
        )}
      </div>
    </DashboardLayout>
  );
}
