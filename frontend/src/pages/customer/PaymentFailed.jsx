import { useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { AlertTriangle, Loader2, RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { loadRazorpayCheckoutScript } from '../../utils/razorpayLoader';
import { ROUTES } from '../../constants/routes';

export default function PaymentFailed() {
  const { orderId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const [retrying, setRetrying] = useState(false);
  const [error, setError] = useState(location.state?.reason || '');

  const handleRetryPayment = async () => {
    setError('');
    setRetrying(true);
    try {
      const session = await paymentGatewayService.createRazorpayOrder(Number(orderId));
      const Razorpay = await loadRazorpayCheckoutScript();
      const options = {
        key: session.razorpayKeyId,
        amount: session.amountInPaise,
        currency: session.currency || 'INR',
        name: session.businessName || 'Arun Wholesale Mandi',
        description: `Wholesale Order ${session.orderNumber}`,
        order_id: session.providerOrderId,
        prefill: {
          name: session.customerName || '',
          email: session.customerEmail || '',
          contact: session.customerPhone || '',
        },
        theme: { color: '#166534' },
        handler: async (response) => {
          await paymentGatewayService.verifyRazorpayPayment({
            orderId: Number(orderId),
            paymentId: session.paymentId,
            razorpayOrderId: response.razorpay_order_id,
            razorpayPaymentId: response.razorpay_payment_id,
            razorpaySignature: response.razorpay_signature,
          });
          navigate(`/payment/success/${orderId}`, { replace: true });
        },
      };
      const rzp = new Razorpay(options);
      rzp.on('payment.failed', (resp) => {
        setError(resp?.error?.description || 'Payment authorization failed.');
      });
      rzp.open();
    } catch (err) {
      setError(err?.message || 'Unable to re-initiate payment. Verify stock reservation or try COD.');
    } finally {
      setRetrying(false);
    }
  };

  return (
    <DashboardLayout
      title="Payment Incomplete"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'Payment Failed' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="mx-auto max-w-xl rounded-3xl border border-red-200 bg-white p-8 shadow-sm text-center space-y-5">
        <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-red-50 text-danger">
          <AlertTriangle className="h-9 w-9" aria-hidden="true" />
        </div>
        <div>
          <h2 className="font-display text-2xl font-bold text-dark">Payment Could Not Be Completed</h2>
          <p className="mt-2 text-sm text-muted">
            {error || 'The online transaction was cancelled or declined before capture. Your order remains unpaid until verified.'}
          </p>
        </div>

        <div className="flex flex-wrap justify-center gap-3 pt-2">
          <button
            type="button"
            onClick={handleRetryPayment}
            disabled={retrying}
            className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60"
          >
            {retrying ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
            Retry Online Payment
          </button>
          <Link
            to={ROUTES.CUSTOMER_ORDERS}
            className="inline-flex items-center gap-2 rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-semibold text-dark hover:bg-gray-50"
          >
            Back to My Orders
          </Link>
        </div>
      </div>
    </DashboardLayout>
  );
}
