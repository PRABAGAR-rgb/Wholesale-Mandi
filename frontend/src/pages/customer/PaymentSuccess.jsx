import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { CheckCircle2, Download, FileText, MapPin } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { invoiceService } from '../../services/invoiceService';
import { formatCurrency } from '../../utils/currencyFormatter';
import { ROUTES } from '../../constants/routes';

export default function PaymentSuccess() {
  const { orderId } = useParams();
  const [payments, setPayments] = useState([]);
  const [invoice, setInvoice] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    Promise.all([
      paymentGatewayService.getOrderPayments(orderId),
      invoiceService.getInvoiceByOrder(orderId).catch(() => null),
    ])
      .then(([payList, inv]) => {
        if (!active) return;
        setPayments(payList || []);
        setInvoice(inv);
      })
      .catch((err) => {
        if (active) setError(err?.message || 'Unable to load payment confirmation details.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [orderId]);

  const latest = payments[0] || null;

  const handleDownloadPdf = async () => {
    if (!invoice?.id) return;
    try {
      const blob = await invoiceService.downloadInvoicePdf(invoice.id);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${(invoice.invoiceNumber || 'invoice').replace(/[^A-Za-z0-9._-]/g, '_')}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.message || 'Unable to download invoice PDF.');
    }
  };

  return (
    <DashboardLayout
      title="Payment Confirmed"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'Payment Success' }]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading payment receipt & invoice..." />
      ) : error ? (
        <ErrorMessage message={error} />
      ) : (
        <div className="mx-auto max-w-2xl rounded-3xl border border-emerald-200 bg-white p-8 shadow-sm text-center space-y-6">
          <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-mint-bg text-primary">
            <CheckCircle2 className="h-9 w-9" aria-hidden="true" />
          </div>
          <div>
            <h2 className="font-display text-2xl font-bold text-dark">Online Payment Verified!</h2>
            <p className="mt-1 text-sm text-muted">
              Thank you. Your wholesale order <strong className="text-dark">{latest?.orderNumber || `#${orderId}`}</strong> is paid and confirmed.
            </p>
          </div>

          {latest && (
            <div className="rounded-2xl bg-surface p-5 text-left text-sm space-y-2">
              <div className="flex justify-between">
                <span className="text-muted">Payment Reference</span>
                <span className="font-semibold text-dark">{latest.paymentReference || '-'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-muted">Gateway Transaction ID</span>
                <span className="font-mono text-xs text-dark">{latest.providerPaymentId || '-'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-muted">Status</span>
                <OrderStatusBadge status={latest.paymentStatus} />
              </div>
              <div className="flex justify-between border-t border-gray-200 pt-2 font-bold text-primary">
                <span>Amount Captured</span>
                <span>{formatCurrency(latest.capturedAmount || latest.expectedAmount)}</span>
              </div>
            </div>
          )}

          <div className="flex flex-wrap justify-center gap-3">
            {invoice && (
              <>
                <button
                  type="button"
                  onClick={handleDownloadPdf}
                  className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
                >
                  <Download className="h-4 w-4" aria-hidden="true" />
                  Download Invoice ({invoice.invoiceNumber})
                </button>
                <Link
                  to={`/customer/invoices/${invoice.id}`}
                  className="inline-flex items-center gap-2 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2.5 text-sm font-semibold text-primary hover:bg-emerald-100"
                >
                  <FileText className="h-4 w-4" aria-hidden="true" />
                  View Invoice
                </Link>
              </>
            )}
            {latest?.orderNumber && (
              <Link
                to={`/orders/${encodeURIComponent(latest.orderNumber)}/track`}
                className="inline-flex items-center gap-2 rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-semibold text-dark hover:bg-gray-50"
              >
                <MapPin className="h-4 w-4" aria-hidden="true" />
                Track Order
              </Link>
            )}
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
