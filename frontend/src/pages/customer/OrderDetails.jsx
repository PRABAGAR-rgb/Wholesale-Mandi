import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Ban, CheckCircle2, Clock, CreditCard, FileText, Loader2, MapPin, RotateCcw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { orderService } from '../../services/orderService';
import { invoiceService } from '../../services/invoiceService';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { loadRazorpayCheckoutScript } from '../../utils/razorpayLoader';
import { useCart } from '../../hooks/useCart';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

const CANCELLATION_REASONS = [
  { value: 'CUSTOMER_CHANGED_MIND', label: 'Changed business procurement requirement' },
  { value: 'ORDERED_WRONG_QUANTITY', label: 'Ordered wrong wholesale quantity' },
  { value: 'DELIVERY_DELAY_TOO_LONG', label: 'Delivery schedule no longer fits' },
  { value: 'PRICE_OR_STOCK_CHANGE', label: 'Adjusting items or quantities' },
  { value: 'OTHER', label: 'Other reason' },
];

const TRACKING_STAGES = ['PLACED', 'CONFIRMED', 'PACKED', 'READY_FOR_DISPATCH', 'DISPATCHED', 'DELIVERED'];

function formatSnapshot(raw) {
  if (!raw) return 'Not available';
  try {
    const obj = JSON.parse(raw);
    if (obj.pickupLocation) return `${obj.recipientName} — Self Pickup: ${obj.pickupLocation}`;
    return [obj.recipientName, obj.businessName, obj.addressLine1, obj.landmark, obj.city, obj.state, obj.postalCode]
      .filter(Boolean)
      .join(', ');
  } catch {
    return raw;
  }
}

export default function OrderDetails() {
  const { orderNumber } = useParams();
  const navigate = useNavigate();
  const { refreshServerCart } = useCart();

  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showCancelModal, setShowCancelModal] = useState(false);
  const [cancelReason, setCancelReason] = useState('CUSTOMER_CHANGED_MIND');
  const [cancelRemarks, setCancelRemarks] = useState('');
  const [submittingCancel, setSubmittingCancel] = useState(false);
  const [feedback, setFeedback] = useState('');

  const loadOrder = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await orderService.getMyOrderDetails(orderNumber);
      setOrder(data);
    } catch (err) {
      setError(err?.message || 'Unable to load wholesale order details.');
    } finally {
      setLoading(false);
    }
  }, [orderNumber]);

  useEffect(() => {
    loadOrder();
  }, [loadOrder]);

  const currentStageIndex = useMemo(() => {
    if (!order) return -1;
    return TRACKING_STAGES.indexOf(order.orderStatus);
  }, [order]);

  const handleCancelOrder = async (e) => {
    e.preventDefault();
    setSubmittingCancel(true);
    setFeedback('');
    try {
      const updated = await orderService.cancelMyOrder(orderNumber, {
        reason: cancelReason,
        remarks: cancelRemarks.trim() || null,
      });
      setOrder(updated);
      setShowCancelModal(false);
      setFeedback('Order cancelled and reserved inventory has been released.');
    } catch (err) {
      setFeedback(err?.message || 'Unable to cancel order.');
    } finally {
      setSubmittingCancel(false);
    }
  };

  const handleReorder = async () => {
    try {
      await orderService.reorder(orderNumber);
      await refreshServerCart();
      navigate(ROUTES.CART);
    } catch (err) {
      setFeedback(err?.message || 'Unable to reorder items.');
    }
  };

  const handleOpenInvoice = async () => {
    if (!order?.id) return;
    try {
      const inv = await invoiceService.getInvoiceByOrder(order.id);
      navigate(`/customer/invoices/${inv.id}`);
    } catch (err) {
      setFeedback(err?.message || 'Unable to load invoice for this order.');
    }
  };

  const handlePayOnlineNow = async () => {
    if (!order?.id) return;
    try {
      const session = await paymentGatewayService.createRazorpayOrder(order.id);
      const Razorpay = await loadRazorpayCheckoutScript();
      const rzp = new Razorpay({
        key: session.razorpayKeyId,
        amount: session.amountInPaise,
        currency: session.currency || 'INR',
        name: session.businessName || 'Arun Wholesale Mandi',
        description: `Wholesale Order ${order.orderNumber}`,
        order_id: session.providerOrderId,
        theme: { color: '#166534' },
        handler: async (resp) => {
          await paymentGatewayService.verifyRazorpayPayment({
            orderId: order.id,
            paymentId: session.paymentId,
            razorpayOrderId: resp.razorpay_order_id,
            razorpayPaymentId: resp.razorpay_payment_id,
            razorpaySignature: resp.razorpay_signature,
          });
          navigate(`/payment/success/${order.id}`);
        },
      });
      rzp.open();
    } catch (err) {
      setFeedback(err?.message || 'Unable to start Razorpay checkout.');
    }
  };

  return (
    <DashboardLayout
      title={`Order ${orderNumber}`}
      roleLabel="Wholesale Buyer"
      breadcrumbs={[
        { label: 'My Orders', to: ROUTES.CUSTOMER_ORDERS },
        { label: orderNumber },
      ]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading wholesale order..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadOrder} />
      ) : order ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <div>
              <Link
                to={ROUTES.CUSTOMER_ORDERS}
                className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline"
              >
                <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
                Back to My Orders
              </Link>
              <div className="mt-2 flex flex-wrap items-center gap-2.5">
                <h2 className="font-display text-2xl font-bold text-dark">{order.orderNumber}</h2>
                <OrderStatusBadge status={order.orderStatus} />
                <OrderStatusBadge status={order.paymentStatus} />
              </div>
              <p className="mt-1 text-xs text-muted">
                Placed on {new Date(order.placedAt).toLocaleString()} · {String(order.deliveryMethod).replace(/_/g, ' ')} ·{' '}
                {String(order.paymentMethod).replace(/_/g, ' ')}
              </p>
            </div>

            <div className="flex flex-wrap gap-2">
              {order.paymentMethod === 'RAZORPAY_ONLINE' && !['PAID', 'CAPTURED', 'REFUNDED'].includes(order.paymentStatus) && order.orderStatus !== 'CANCELLED' && (
                <button
                  type="button"
                  onClick={handlePayOnlineNow}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-amber-500 px-4 py-2 text-xs font-semibold text-white hover:bg-amber-600"
                >
                  <CreditCard className="h-4 w-4" aria-hidden="true" />
                  Pay Online Now
                </button>
              )}
              <Link
                to={`/orders/${encodeURIComponent(order.orderNumber)}/track`}
                className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2 text-xs font-semibold text-primary hover:bg-emerald-100"
              >
                <MapPin className="h-4 w-4" aria-hidden="true" />
                Track &amp; OTP
              </Link>
              <button
                type="button"
                onClick={handleOpenInvoice}
                className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-4 py-2 text-xs font-semibold text-dark hover:bg-gray-50"
              >
                <FileText className="h-4 w-4" aria-hidden="true" />
                Invoice / Bill
              </button>
              {order.cancellable && (
                <button
                  type="button"
                  onClick={() => setShowCancelModal(true)}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-red-200 bg-red-50 px-4 py-2 text-xs font-semibold text-danger hover:bg-red-100"
                >
                  <Ban className="h-4 w-4" aria-hidden="true" />
                  Cancel Order
                </button>
              )}
              <button
                type="button"
                onClick={handleReorder}
                className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
              >
                <RotateCcw className="h-4 w-4" aria-hidden="true" />
                Reorder Items
              </button>
            </div>
          </div>

          {feedback && (
            <div className="rounded-xl bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
              {feedback}
            </div>
          )}

          {/* Tracking Progress Bar */}
          {currentStageIndex >= 0 ? (
            <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
              <h3 className="font-display text-base font-bold text-dark">Live Order Tracking</h3>
              <ol className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-6">
                {TRACKING_STAGES.map((stage, idx) => {
                  const done = idx <= currentStageIndex;
                  return (
                    <li
                      key={stage}
                      className={`rounded-xl border p-3 text-center text-xs font-semibold ${
                        done ? 'border-emerald-300 bg-mint-bg text-primary' : 'border-gray-200 bg-surface text-muted'
                      }`}
                    >
                      <CheckCircle2
                        className={`mx-auto mb-1 h-4 w-4 ${done ? 'text-primary' : 'text-gray-300'}`}
                        aria-hidden="true"
                      />
                      {stage.replace(/_/g, ' ')}
                    </li>
                  );
                })}
              </ol>
            </div>
          ) : (
            <div className="flex items-start gap-2 rounded-2xl border border-red-200 bg-red-50 p-4 text-sm text-danger">
              <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" />
              <div>
                <p className="font-bold">Order Status: {order.orderStatus}</p>
                {order.cancellationRemarks && <p className="text-xs">{order.cancellationRemarks}</p>}
              </div>
            </div>
          )}

          {/* Address + Financials */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs lg:col-span-2">
              <h3 className="font-display text-base font-bold text-dark">Delivery &amp; Fulfillment Details</h3>
              <div className="mt-3 space-y-2 text-sm">
                <p><strong className="text-dark">Delivery Address:</strong> <span className="text-muted">{formatSnapshot(order.deliveryAddressSnapshot)}</span></p>
                <p><strong className="text-dark">Billing Address:</strong> <span className="text-muted">{formatSnapshot(order.billingAddressSnapshot)}</span></p>
                {order.scheduledDeliveryDate && (
                  <p><strong className="text-dark">Scheduled Date:</strong> <span className="text-muted">{order.scheduledDeliveryDate} {order.scheduledSlotLabel ? `(${order.scheduledSlotLabel})` : ''}</span></p>
                )}
                {order.customerNotes && (
                  <p><strong className="text-dark">Customer Notes:</strong> <span className="text-muted">{order.customerNotes}</span></p>
                )}
              </div>

              <h4 className="mt-6 font-display text-sm font-bold text-dark">Ordered Items</h4>
              <div className="mt-2 divide-y divide-gray-100 rounded-xl border border-gray-100">
                {(order.items || []).map((item) => (
                  <div key={item.id} className="flex items-center justify-between gap-4 p-3 text-sm">
                    <div>
                      <p className="font-semibold text-dark">{item.productNameSnapshot}</p>
                      <p className="text-xs text-muted">
                        SKU: {item.skuSnapshot} · {item.supplierName} ·{' '}
                        {formatQuantity(item.quantity, item.unit)} × {formatCurrency(item.unitPrice)}/{formatUnitLabel(item.unit)}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="font-bold text-dark">{formatCurrency(item.totalPrice)}</p>
                      <OrderStatusBadge status={item.fulfillmentStatus} />
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="space-y-6">
              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <h3 className="font-display text-base font-bold text-dark">Order Totals</h3>
                <dl className="mt-3 space-y-2 text-sm">
                  <div className="flex justify-between">
                    <dt className="text-muted">Wholesale Subtotal</dt>
                    <dd className="font-semibold">{formatCurrency(order.subtotal)}</dd>
                  </div>
                  {Number(order.discountAmount || 0) > 0 && (
                    <div className="flex justify-between text-emerald-700">
                      <dt>Bulk Savings</dt>
                      <dd className="font-semibold">-{formatCurrency(order.discountAmount)}</dd>
                    </div>
                  )}
                  <div className="flex justify-between">
                    <dt className="text-muted">Tax</dt>
                    <dd className="font-semibold">{formatCurrency(order.taxAmount)}</dd>
                  </div>
                  <div className="flex justify-between">
                    <dt className="text-muted">Delivery</dt>
                    <dd className="font-semibold">{formatCurrency(order.deliveryCharge)}</dd>
                  </div>
                  <div className="flex justify-between border-t border-gray-100 pt-2 font-display text-lg font-bold text-primary">
                    <dt>Total (COD)</dt>
                    <dd>{formatCurrency(order.totalAmount)}</dd>
                  </div>
                </dl>
              </div>

              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <h3 className="font-display text-base font-bold text-dark">Order Timeline</h3>
                <ol className="mt-3 space-y-3">
                  {(order.timeline || []).map((entry) => (
                    <li key={entry.id} className="border-l-2 border-emerald-200 pl-3 text-xs">
                      <p className="font-bold text-dark">{String(entry.newStatus).replace(/_/g, ' ')}</p>
                      <p className="mt-0.5 text-muted">{entry.customerVisibleMessage || entry.remarks}</p>
                      <p className="mt-0.5 inline-flex items-center gap-1 text-[11px] text-gray-400">
                        <Clock className="h-3 w-3" />
                        {new Date(entry.createdAt).toLocaleString()}
                      </p>
                    </li>
                  ))}
                </ol>
              </div>
            </div>
          </div>

          {showCancelModal && (
            <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
              <form
                onSubmit={handleCancelOrder}
                className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl"
              >
                <h3 className="font-display text-lg font-bold text-dark">Cancel Wholesale Order</h3>
                <p className="mt-1 text-xs text-muted">
                  Cancelling {order.orderNumber} will immediately release reserved vegetable stock back to the mandi.
                </p>

                <label className="mt-4 block text-xs font-semibold text-dark">Cancellation Reason</label>
                <select
                  value={cancelReason}
                  onChange={(e) => setCancelReason(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                >
                  {CANCELLATION_REASONS.map((r) => (
                    <option key={r.value} value={r.value}>
                      {r.label}
                    </option>
                  ))}
                </select>

                <label className="mt-3 block text-xs font-semibold text-dark">Remarks (Optional)</label>
                <textarea
                  rows={3}
                  value={cancelRemarks}
                  onChange={(e) => setCancelRemarks(e.target.value)}
                  placeholder="Additional notes..."
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />

                <div className="mt-5 flex justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => setShowCancelModal(false)}
                    className="rounded-xl border border-gray-200 px-4 py-2 text-xs font-semibold text-dark"
                  >
                    Keep Order
                  </button>
                  <button
                    type="submit"
                    disabled={submittingCancel}
                    className="inline-flex items-center gap-1.5 rounded-xl bg-danger px-4 py-2 text-xs font-semibold text-white hover:bg-red-700"
                  >
                    {submittingCancel && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                    Confirm Cancellation
                  </button>
                </div>
              </form>
            </div>
          )}
        </div>
      ) : null}
    </DashboardLayout>
  );
}
