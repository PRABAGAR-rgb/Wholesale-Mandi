import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { RefreshCw, Wallet } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { erpService } from '../../services/erpService';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function MyPaymentHistory() {
  const [tab, setTab] = useState('gateway');
  const [payments, setPayments] = useState([]);
  const [gatewayPayments, setGatewayPayments] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadPayments = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      if (tab === 'gateway') {
        const gwRes = await paymentGatewayService.getMyPayments({ page, size: 15 });
        setGatewayPayments(gwRes?.content || []);
        setTotalPages(gwRes?.totalPages || 0);
        setTotalElements(gwRes?.totalElements || 0);
      } else {
        const res = await erpService.getMyPayments({ page, size: 15 });
        setPayments(res?.content || []);
        setTotalPages(res?.totalPages || 0);
        setTotalElements(res?.totalElements || 0);
      }
    } catch (err) {
      setError(err?.message || 'Unable to load payment history.');
    } finally {
      setLoading(false);
    }
  }, [page, tab]);

  useEffect(() => {
    loadPayments();
  }, [loadPayments]);

  return (
    <DashboardLayout
      title="My Payment History"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'Payments' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="mb-5 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => {
            setTab('gateway');
            setPage(0);
          }}
          className={`rounded-xl px-4 py-2 text-xs font-semibold ${
            tab === 'gateway' ? 'bg-primary text-white' : 'border border-gray-200 bg-white text-dark'
          }`}
        >
          Order &amp; Razorpay Payments
        </button>
        <button
          type="button"
          onClick={() => {
            setTab('manual');
            setPage(0);
          }}
          className={`rounded-xl px-4 py-2 text-xs font-semibold ${
            tab === 'manual' ? 'bg-primary text-white' : 'border border-gray-200 bg-white text-dark'
          }`}
        >
          Credit &amp; Offline Receipts
        </button>
      </div>

      {error && <ErrorMessage message={error} onRetry={loadPayments} />}
      {loading ? (
        <LoadingSpinner label="Loading payment receipts..." />
      ) : tab === 'gateway' ? (
        gatewayPayments.length === 0 ? (
          <EmptyState icon={Wallet} title="No order payments recorded yet" description="Online Razorpay and COD order payment statuses appear here." />
        ) : (
          <div className="space-y-4">
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Payment / Order</th>
                    <th className="px-4 py-3">Provider / Method</th>
                    <th className="px-4 py-3">Gateway Txn ID</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Amount</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {gatewayPayments.map((gp) => (
                    <tr key={gp.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-mono font-bold text-primary">{gp.paymentReference || `PAY-${gp.id}`}</p>
                        <Link to={`/orders/${encodeURIComponent(gp.orderNumber)}`} className="text-muted hover:text-primary hover:underline">
                          {gp.orderNumber}
                        </Link>
                      </td>
                      <td className="px-4 py-3 text-xs font-semibold">
                        {gp.paymentProvider || 'MANUAL'} · {gp.paymentMethod}
                      </td>
                      <td className="px-4 py-3 font-mono text-xs text-muted">{gp.providerPaymentId || gp.providerOrderId || '—'}</td>
                      <td className="px-4 py-3"><OrderStatusBadge status={gp.paymentStatus} /></td>
                      <td className="px-4 py-3 text-right font-bold">{formatCurrency(gp.capturedAmount || gp.expectedAmount)}</td>
                      <td className="px-4 py-3 text-right">
                        {gp.paymentMethod === 'RAZORPAY_ONLINE' && ['CREATED', 'FAILED', 'EXPIRED', 'PENDING'].includes(gp.paymentStatus) ? (
                          <Link
                            to={`/payment/failed/${gp.orderId}`}
                            className="inline-flex items-center gap-1 rounded-lg bg-amber-500 px-2.5 py-1 text-xs font-semibold text-white hover:bg-amber-600"
                          >
                            <RefreshCw className="h-3 w-3" /> Retry
                          </Link>
                        ) : (
                          <Link to={`/orders/${encodeURIComponent(gp.orderNumber)}`} className="text-xs font-semibold text-primary hover:underline">
                            Order
                          </Link>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
          </div>
        )
      ) : payments.length === 0 ? (
        <EmptyState icon={Wallet} title="No manual payments recorded yet" description="Confirmed cash, bank transfer, UPI, or cheque receipts appear here." />
      ) : (
        <div className="space-y-4">
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Payment Ref / Date</th>
                  <th className="px-4 py-3">Method</th>
                  <th className="px-4 py-3">External Ref</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {payments.map((p) => (
                  <tr key={p.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-mono font-bold text-primary">{p.paymentReference}</p>
                      <p className="text-muted">{p.paymentDate}</p>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold">{p.paymentMethod}</td>
                    <td className="px-4 py-3 text-xs text-muted">{p.externalReference || '—'}</td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {p.verificationStatus}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(p.amount)}</td>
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
