import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { CheckCircle2, ClipboardList, PackageCheck, ShoppingBag, Truck } from 'lucide-react';
import { ROUTES } from '../../constants/routes';
import { orderService } from '../../services/orderService';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorState from '../../components/common/ErrorState';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

export default function OrderSuccess() {
  const { orderNumber } = useParams();
  const location = useLocation();
  const [order, setOrder] = useState(location.state?.order || null);
  const [loading, setLoading] = useState(!location.state?.order);
  const [error, setError] = useState('');

  useEffect(() => {
    if (order) return;
    let active = true;
    orderService
      .getMyOrderDetails(orderNumber)
      .then((res) => {
        if (active) setOrder(res);
      })
      .catch((err) => {
        if (active) setError(err?.message || 'Unable to load order confirmation.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [order, orderNumber]);

  if (loading) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <LoadingSpinner label="Loading order confirmation..." />
      </div>
    );
  }

  if (error || !order) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <ErrorState title="Order Confirmation Unavailable" message={error || 'Order not found.'} />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="rounded-3xl border border-emerald-200 bg-white p-8 shadow-sm">
        <div className="flex flex-col items-center text-center">
          <span className="flex h-16 w-16 items-center justify-center rounded-2xl bg-mint-bg text-primary">
            <CheckCircle2 className="h-9 w-9" aria-hidden="true" />
          </span>
          <h1 className="mt-4 font-display text-3xl font-bold text-dark">
            Wholesale Order Confirmed!
          </h1>
          <p className="mt-2 text-sm text-muted">
            Order <strong className="text-dark">{order.orderNumber}</strong> has been placed and fresh produce inventory has been reserved.
          </p>
          <div className="mt-4 flex flex-wrap justify-center gap-2">
            <OrderStatusBadge status={order.orderStatus} />
            <OrderStatusBadge status={order.paymentStatus} />
          </div>
        </div>

        <div className="mt-8 grid grid-cols-1 gap-4 rounded-2xl bg-surface p-5 text-sm sm:grid-cols-3">
          <div>
            <p className="text-xs font-semibold text-muted">Payment Method</p>
            <p className="mt-1 font-bold text-dark">{String(order.paymentMethod).replace(/_/g, ' ')}</p>
          </div>
          <div>
            <p className="text-xs font-semibold text-muted">Delivery Mode</p>
            <p className="mt-1 font-bold text-dark">{String(order.deliveryMethod).replace(/_/g, ' ')}</p>
            {order.scheduledDeliveryDate && (
              <p className="text-xs text-muted">Date: {order.scheduledDeliveryDate}</p>
            )}
          </div>
          <div>
            <p className="text-xs font-semibold text-muted">Order Total</p>
            <p className="mt-1 font-display text-xl font-bold text-primary">
              {formatCurrency(order.totalAmount)}
            </p>
          </div>
        </div>

        <div className="mt-6">
          <h2 className="font-display text-base font-bold text-dark">Reserved Line Items</h2>
          <div className="mt-3 divide-y divide-gray-100 rounded-2xl border border-gray-200">
            {(order.items || []).map((item) => (
              <div key={item.id} className="flex items-center justify-between gap-4 p-4 text-sm">
                <div>
                  <p className="font-semibold text-dark">{item.productNameSnapshot}</p>
                  <p className="text-xs text-muted">
                    {formatQuantity(item.quantity, item.unit)} × {formatCurrency(item.unitPrice)}/{formatUnitLabel(item.unit)} · {item.supplierName}
                  </p>
                </div>
                <p className="font-bold text-dark">{formatCurrency(item.totalPrice)}</p>
              </div>
            ))}
          </div>
        </div>

        <div className="mt-8 flex flex-wrap justify-center gap-3">
          <Link
            to={`/orders/${encodeURIComponent(order.orderNumber)}/track`}
            className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
          >
            <Truck className="h-4 w-4" aria-hidden="true" />
            Track Order Status
          </Link>
          <Link
            to={ROUTES.CUSTOMER_ORDERS}
            className="inline-flex items-center gap-2 rounded-xl border border-emerald-200 bg-mint-bg px-5 py-2.5 text-sm font-semibold text-primary hover:bg-emerald-100"
          >
            <ClipboardList className="h-4 w-4" aria-hidden="true" />
            View All Orders
          </Link>
          <Link
            to={ROUTES.PRODUCTS}
            className="inline-flex items-center gap-2 rounded-xl border border-gray-200 bg-white px-5 py-2.5 text-sm font-semibold text-dark hover:border-primary"
          >
            <ShoppingBag className="h-4 w-4" aria-hidden="true" />
            Continue Shopping
          </Link>
        </div>
      </div>
    </div>
  );
}
