import { useCallback, useEffect, useState } from 'react';
import { FileText, Search, Send, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { formatCurrency } from '../../utils/currencyFormatter';

const QUOTE_STATUSES = [
  '',
  'REQUESTED',
  'UNDER_REVIEW',
  'QUOTED',
  'REVISION_REQUESTED',
  'ACCEPTED',
  'REJECTED',
  'EXPIRED',
  'CONVERTED_TO_ORDER',
];

export default function QuotationManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [quotes, setQuotes] = useState([]);
  const [status, setStatus] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [activeQuote, setActiveQuote] = useState(null);
  const [offeredItems, setOfferedItems] = useState([]);
  const [discountAmount, setDiscountAmount] = useState('0');
  const [adminNotes, setAdminNotes] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadQuotes = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await erpService.listAdminQuotations({
        status: status || undefined,
        search: search.trim() || undefined,
        page,
        size: 15,
      });
      setQuotes(res?.content || []);
      setTotalPages(res?.totalPages || 0);
      setTotalElements(res?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load customer quotations.');
    } finally {
      setLoading(false);
    }
  }, [status, search, page]);

  useEffect(() => {
    loadQuotes();
  }, [loadQuotes]);

  const openEditor = (q) => {
    setActiveQuote(q);
    setDiscountAmount(String(q.discountAmount || 0));
    setAdminNotes(q.adminNotes || '');
    setOfferedItems(
      (q.items || []).map((it) => ({
        quotationItemId: it.id,
        productName: it.productNameSnapshot,
        requestedQuantity: it.requestedQuantity,
        offeredQuantity: String(it.offeredQuantity || it.requestedQuantity),
        offeredUnitPrice: String(it.offeredUnitPrice || it.targetUnitPrice || '25'),
        notes: it.notes || '',
      }))
    );
  };

  const handleSendOffer = async (e) => {
    e.preventDefault();
    if (!activeQuote) return;
    setError('');
    setFeedback('');
    try {
      const payload = {
        discountAmount: Number(discountAmount || 0),
        adminNotes: adminNotes.trim() || null,
        items: offeredItems.map((it) => ({
          quotationItemId: it.quotationItemId,
          offeredQuantity: Number(it.offeredQuantity),
          offeredUnitPrice: Number(it.offeredUnitPrice),
          notes: it.notes || null,
        })),
      };
      if (activeQuote.status === 'QUOTED') {
        await erpService.reviseQuotation(activeQuote.id, payload);
      } else {
        await erpService.respondQuotation(activeQuote.id, payload);
      }
      setFeedback(`Quotation ${activeQuote.quoteNumber} sent cleanly to buyer.`);
      setActiveQuote(null);
      await loadQuotes();
    } catch (err) {
      setError(err?.message || 'Unable to send quotation offer.');
    }
  };

  const handleReject = async (id) => {
    setError('');
    setFeedback('');
    try {
      await erpService.rejectAdminQuotation(id, 'Rejected by Mandi pricing desk');
      setFeedback('Quotation rejected.');
      await loadQuotes();
    } catch (err) {
      setError(err?.message || 'Unable to reject quotation.');
    }
  };

  return (
    <DashboardLayout
      title="Bulk Quotation Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Sales' }, { label: 'Quotations' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="relative min-w-[220px] flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search quote # or buyer..."
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm"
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
            <option value="">All Quotation Statuses</option>
            {QUOTE_STATUSES.filter(Boolean).map((s) => (
              <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>
            ))}
          </select>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadQuotes} />}

        {activeQuote && (
          <form onSubmit={handleSendOffer} className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-xs space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-dark">
                Price Offer — {activeQuote.quoteNumber} (v{activeQuote.currentVersion})
              </h2>
              <button type="button" onClick={() => setActiveQuote(null)} className="text-xs font-semibold text-muted hover:underline">
                Cancel
              </button>
            </div>

            <div className="space-y-3">
              {offeredItems.map((it, idx) => (
                <div key={it.quotationItemId} className="grid grid-cols-1 gap-3 rounded-xl border border-gray-200 bg-surface/50 p-3 sm:grid-cols-4">
                  <div>
                    <p className="text-xs font-bold text-dark">{it.productName}</p>
                    <p className="text-[11px] text-muted">Requested: {it.requestedQuantity}</p>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Offered Qty</label>
                    <input
                      type="number"
                      step="0.001"
                      value={it.offeredQuantity}
                      onChange={(e) =>
                        setOfferedItems((prev) =>
                          prev.map((row, i) => (i === idx ? { ...row, offeredQuantity: e.target.value } : row))
                        )
                      }
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-muted">Offered Unit Price (Rs.)</label>
                    <input
                      type="number"
                      step="0.01"
                      value={it.offeredUnitPrice}
                      onChange={(e) =>
                        setOfferedItems((prev) =>
                          prev.map((row, i) => (i === idx ? { ...row, offeredUnitPrice: e.target.value } : row))
                        )
                      }
                      className="mt-1 w-full rounded-lg border border-gray-200 bg-white px-2.5 py-1 text-sm"
                    />
                  </div>
                  <div className="flex items-end font-bold text-primary text-sm">
                    Line: {formatCurrency(Number(it.offeredQuantity || 0) * Number(it.offeredUnitPrice || 0))}
                  </div>
                </div>
              ))}
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-semibold text-dark">Additional Bulk Discount (Rs.)</label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={discountAmount}
                  onChange={(e) => setDiscountAmount(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Pricing Terms / Notes</label>
                <input
                  type="text"
                  value={adminNotes}
                  onChange={(e) => setAdminNotes(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>

            <Button type="submit" size="sm">
              <Send className="h-4 w-4" /> Send Wholesale Quote to Buyer
            </Button>
          </form>
        )}

        {loading ? (
          <LoadingSpinner label="Loading wholesale quotations..." />
        ) : quotes.length === 0 ? (
          <EmptyState icon={FileText} title="No bulk quotations found" description="Customer B2B quotation requests appear here for price review." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Quote #</th>
                  <th className="px-4 py-3">Customer</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Version</th>
                  <th className="px-4 py-3 text-right">Grand Total</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {quotes.map((q) => (
                  <tr key={q.id} className="hover:bg-mint-bg/30">
                    <td className="px-4 py-3 font-bold text-primary">
                      {q.quoteNumber}
                      {q.convertedOrderNumber && (
                        <p className="text-[11px] font-normal text-muted">Order: {q.convertedOrderNumber}</p>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-dark">{q.customerName}</p>
                      <p className="text-xs text-muted">{q.customerEmail}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-1 font-semibold text-primary">
                        {String(q.status).replace(/_/g, ' ')}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs">v{q.currentVersion}</td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(q.grandTotal)}</td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        {['REQUESTED', 'UNDER_REVIEW', 'REVISION_REQUESTED', 'QUOTED'].includes(q.status) && (
                          <>
                            <button
                              type="button"
                              onClick={() => openEditor(q)}
                              className="rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                            >
                              {q.status === 'QUOTED' ? 'Revise' : 'Price Quote'}
                            </button>
                            <button
                              type="button"
                              onClick={() => handleReject(q.id)}
                              className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2.5 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                            >
                              <XCircle className="h-3.5 w-3.5" /> Reject
                            </button>
                          </>
                        )}
                      </div>
                    </td>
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
