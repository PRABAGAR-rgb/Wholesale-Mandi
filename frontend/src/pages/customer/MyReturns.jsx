import { useCallback, useEffect, useState } from 'react';
import { RotateCcw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { orderService } from '../../services/orderService';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function MyReturns() {
  const [returns, setReturns] = useState([]);
  const [deliveredOrders, setDeliveredOrders] = useState([]);
  const [selectedOrderNumber, setSelectedOrderNumber] = useState('');
  const [selectedOrder, setSelectedOrder] = useState(null);
  const [reason, setReason] = useState('DAMAGED_VEGETABLES');
  const [customerNotes, setCustomerNotes] = useState('');
  const [itemQtys, setItemQtys] = useState({});
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [retRes, ordRes] = await Promise.all([
        erpService.listMyReturns({ page, size: 15 }),
        orderService.getMyOrders({ status: 'DELIVERED', size: 25 }).catch(() => ({ content: [] })),
      ]);
      setReturns(retRes?.content || []);
      setTotalPages(retRes?.totalPages || 0);
      setTotalElements(retRes?.totalElements || 0);
      setDeliveredOrders(ordRes?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load your return requests.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(() => {
    if (!selectedOrderNumber) {
      setSelectedOrder(null);
      setItemQtys({});
      return;
    }
    orderService
      .getMyOrderDetails(selectedOrderNumber)
      .then((details) => {
        setSelectedOrder(details);
        const init = {};
        (details?.items || []).forEach((it) => {
          init[it.id] = '0';
        });
        setItemQtys(init);
      })
      .catch((err) => setError(err?.message || 'Unable to load order items.'));
  }, [selectedOrderNumber]);

  const handleSubmitReturn = async (e) => {
    e.preventDefault();
    if (!selectedOrder) return;
    const validItems = (selectedOrder.items || [])
      .map((it) => ({ orderItemId: it.id, returnedQuantity: Number(itemQtys[it.id] || 0) }))
      .filter((it) => it.returnedQuantity > 0);
    if (!validItems.length) {
      setError('Enter return quantity for at least one delivered vegetable.');
      return;
    }
    setError('');
    setFeedback('');
    try {
      const created = await erpService.createCustomerReturn({
        orderId: selectedOrder.id,
        reason,
        customerNotes: customerNotes.trim() || null,
        items: validItems,
      });
      setFeedback(`Return request ${created.returnNumber} submitted for Mandi quality review.`);
      setSelectedOrderNumber('');
      setCustomerNotes('');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to submit return request.');
    }
  };

  return (
    <DashboardLayout
      title="My Wholesale Returns"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'Returns' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="space-y-6">
        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        <form onSubmit={handleSubmitReturn} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
          <h2 className="font-display text-lg font-bold text-dark">Request Return for Delivered Vegetables</h2>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div>
              <label className="block text-xs font-semibold text-dark">Delivered Order</label>
              <select
                value={selectedOrderNumber}
                onChange={(e) => setSelectedOrderNumber(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="">Select delivered order...</option>
                {deliveredOrders.map((o) => (
                  <option key={o.id} value={o.orderNumber}>
                    {o.orderNumber} ({formatCurrency(o.totalAmount)})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Return Reason</label>
              <select
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="DAMAGED_VEGETABLES">Damaged Vegetables</option>
                <option value="QUALITY_ISSUE">Quality Issue / Stale</option>
                <option value="INCORRECT_QUANTITY">Short Weight / Quantity</option>
                <option value="INCORRECT_PRODUCT">Wrong Product Delivered</option>
                <option value="OTHER">Other</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Claim Notes</label>
              <input
                type="text"
                value={customerNotes}
                onChange={(e) => setCustomerNotes(e.target.value)}
                placeholder="Describe crate condition or shortage..."
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
          </div>

          {selectedOrder && (
            <div className="space-y-2 border-t border-gray-200 pt-3">
              {(selectedOrder.items || []).map((it) => (
                <div key={it.id} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-gray-200 bg-surface/50 px-3 py-2 text-xs">
                  <span>
                    <strong>{it.productNameSnapshot}</strong> (Delivered: {it.quantity} {it.unit})
                  </span>
                  <input
                    type="number"
                    step="0.001"
                    min="0"
                    max={it.quantity}
                    value={itemQtys[it.id] || '0'}
                    onChange={(e) => setItemQtys((prev) => ({ ...prev, [it.id]: e.target.value }))}
                    className="w-32 rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                    aria-label={`Return quantity for ${it.productNameSnapshot}`}
                  />
                </div>
              ))}
              <Button type="submit" size="sm">Submit Return Request</Button>
            </div>
          )}
        </form>

        {loading ? (
          <LoadingSpinner label="Loading your returns..." />
        ) : returns.length === 0 ? (
          <EmptyState icon={RotateCcw} title="No return requests submitted" description="Return requests and issued refund credits appear here." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Return # / Order</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Refund Credit</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {returns.map((r) => (
                  <tr key={r.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-bold text-primary">{r.returnNumber}</p>
                      <p className="text-muted">{r.orderNumber}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">{r.reason}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {r.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(r.totalRefundCredit)}</td>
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
