import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, FileText, PlusCircle, ShoppingBag, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { erpService } from '../../services/erpService';
import { addressService } from '../../services/addressService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function MyQuotations() {
  const navigate = useNavigate();
  const [quotes, setQuotes] = useState([]);
  const [addresses, setAddresses] = useState([]);
  const [creditAccount, setCreditAccount] = useState(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [convertTarget, setConvertTarget] = useState(null);
  const [deliveryAddressId, setDeliveryAddressId] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('CASH_ON_DELIVERY');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [qRes, addrRes, creditRes] = await Promise.all([
        erpService.listMyQuotations({ page, size: 15 }),
        addressService.listAddresses().catch(() => ({ data: [] })),
        erpService.getMyCredit().catch(() => null),
      ]);
      setQuotes(qRes?.content || []);
      setTotalPages(qRes?.totalPages || 0);
      setTotalElements(qRes?.totalElements || 0);
      const addrList = addrRes?.data || [];
      setAddresses(addrList);
      if (!deliveryAddressId && addrList[0]?.id) setDeliveryAddressId(String(addrList[0].id));
      setCreditAccount(creditRes);
    } catch (err) {
      setError(err?.message || 'Unable to load your quotation requests.');
    } finally {
      setLoading(false);
    }
  }, [page, deliveryAddressId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleConvert = async (e) => {
    e.preventDefault();
    if (!convertTarget || !deliveryAddressId) {
      setError('Please select a saved delivery address to convert quotation to order.');
      return;
    }
    setError('');
    try {
      const idempotencyKey =
        typeof crypto !== 'undefined' && crypto.randomUUID
          ? crypto.randomUUID()
          : `qt-${Date.now()}`;
      const order = await erpService.convertQuotationToOrder(convertTarget.id, {
        deliveryAddressId: Number(deliveryAddressId),
        deliveryMethod: 'STANDARD',
        paymentMethod,
        idempotencyKey,
      });
      navigate(`/orders/success/${encodeURIComponent(order.orderNumber)}`, { state: { order } });
    } catch (err) {
      setError(err?.message || 'Unable to convert quotation to wholesale order.');
    }
  };

  return (
    <DashboardLayout
      title="My Bulk Quotations"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'My Quotations' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="space-y-6">
        <div className="flex justify-end">
          <Button to={ROUTES.CUSTOMER_REQUEST_QUOTATION} size="sm">
            <PlusCircle className="h-4 w-4" /> Request New Quotation
          </Button>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {convertTarget && (
          <form onSubmit={handleConvert} className="rounded-2xl border border-emerald-200 bg-mint-bg p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-dark">
                Convert {convertTarget.quoteNumber} to Wholesale Order ({formatCurrency(convertTarget.grandTotal)})
              </h2>
              <button type="button" onClick={() => setConvertTarget(null)} className="text-xs font-semibold text-muted hover:underline">
                Cancel
              </button>
            </div>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-semibold text-dark">Delivery Address *</label>
                <select
                  value={deliveryAddressId}
                  onChange={(e) => setDeliveryAddressId(e.target.value)}
                  required
                  className="mt-1 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                >
                  <option value="">Select saved address...</option>
                  {addresses.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.recipientName} — {a.addressLine1}, {a.city} ({a.postalCode})
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Payment Method</label>
                <select
                  value={paymentMethod}
                  onChange={(e) => setPaymentMethod(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                >
                  <option value="CASH_ON_DELIVERY">Cash on Delivery (COD)</option>
                  {creditAccount?.creditEnabled && creditAccount?.creditStatus === 'ACTIVE' && (
                    <option value="CREDIT">
                      Wholesale Credit (Available: {formatCurrency(creditAccount.availableCredit)})
                    </option>
                  )}
                </select>
              </div>
            </div>
            <Button type="submit" size="sm">
              <ShoppingBag className="h-4 w-4" /> Confirm &amp; Place Wholesale Order
            </Button>
          </form>
        )}

        {loading ? (
          <LoadingSpinner label="Loading your quotations..." />
        ) : quotes.length === 0 ? (
          <EmptyState
            icon={FileText}
            title="No bulk quotation requests yet"
            description="Request custom wholesale pricing for large restaurant, hotel, or supermarket quantities."
          />
        ) : (
          <div className="space-y-4">
            {quotes.map((q) => (
              <div key={q.id} className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="font-display text-base font-bold text-primary">{q.quoteNumber}</span>
                    <span className="ml-2 rounded-full bg-mint-bg px-2.5 py-0.5 text-xs font-semibold text-primary">
                      {String(q.status).replace(/_/g, ' ')}
                    </span>
                    <span className="ml-2 text-xs text-muted">v{q.currentVersion}</span>
                  </div>
                  <div className="text-right">
                    <p className="text-lg font-bold text-dark">{formatCurrency(q.grandTotal)}</p>
                    {q.validUntil && (
                      <p className="text-[11px] text-muted">Valid until {new Date(q.validUntil).toLocaleString()}</p>
                    )}
                  </div>
                </div>

                <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 text-xs">
                  {(q.items || []).map((it) => (
                    <div key={it.id} className="flex justify-between rounded-lg bg-surface px-3 py-2">
                      <span>{it.productNameSnapshot} ({it.offeredQuantity || it.requestedQuantity} {it.unit})</span>
                      <span className="font-semibold">
                        {it.offeredUnitPrice ? `${formatCurrency(it.offeredUnitPrice)}/unit` : 'Awaiting price'}
                      </span>
                    </div>
                  ))}
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
                  <div className="text-xs text-muted">
                    {q.adminNotes && <span>Mandi Desk: {q.adminNotes}</span>}
                    {q.convertedOrderNumber && (
                      <Link to={`/orders/${encodeURIComponent(q.convertedOrderNumber)}`} className="font-semibold text-primary hover:underline">
                        Converted Order: {q.convertedOrderNumber}
                      </Link>
                    )}
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {q.status === 'QUOTED' && (
                      <>
                        <Button
                          size="sm"
                          onClick={async () => {
                            await erpService.acceptQuotation(q.id);
                            setFeedback(`Accepted ${q.quoteNumber}. You can now convert it to a wholesale order.`);
                            loadData();
                          }}
                        >
                          <CheckCircle2 className="h-4 w-4" /> Accept Quote
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={async () => {
                            await erpService.requestQuotationRevision(q.id, 'Please review bulk tier discount');
                            setFeedback(`Revision requested for ${q.quoteNumber}.`);
                            loadData();
                          }}
                        >
                          Request Revision
                        </Button>
                        <Button
                          size="sm"
                          variant="danger"
                          onClick={async () => {
                            await erpService.rejectCustomerQuotation(q.id, 'Price outside budget');
                            setFeedback(`Rejected ${q.quoteNumber}.`);
                            loadData();
                          }}
                        >
                          <XCircle className="h-4 w-4" /> Reject
                        </Button>
                      </>
                    )}
                    {q.status === 'ACCEPTED' && !q.convertedOrderId && (
                      <Button size="sm" onClick={() => setConvertTarget(q)}>
                        <ShoppingBag className="h-4 w-4" /> Convert to Order
                      </Button>
                    )}
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}

        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
      </div>
    </DashboardLayout>
  );
}
