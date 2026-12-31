import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, IndianRupee, Loader2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function CodSettlementManagement() {
  const [unsettled, setUnsettled] = useState([]);
  const [settlements, setSettlements] = useState([]);
  const [partners, setPartners] = useState([]);
  const [partnerId, setPartnerId] = useState('');
  const [settledAmount, setSettledAmount] = useState('');
  const [method, setMethod] = useState('CASH');
  const [extRef, setExtRef] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [unList, setPage, partPage] = await Promise.all([
        deliveryOpsService.getUnsettledCodCollections(partnerId || undefined),
        deliveryOpsService.getCodSettlements({ partnerId: partnerId || undefined, page, size: 20 }),
        deliveryOpsService.getPartners({ page: 0, size: 50 }),
      ]);
      setUnsettled(unList || []);
      setSettlements(setPage?.content || []);
      setTotalPages(setPage?.totalPages || 0);
      setPartners(partPage?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load COD settlements.');
    } finally {
      setLoading(false);
    }
  }, [partnerId, page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSettle = async (e) => {
    e.preventDefault();
    if (!partnerId || !settledAmount) return;
    setSubmitting(true);
    setError('');
    setFeedback('');
    try {
      const created = await deliveryOpsService.createCodSettlement({
        deliveryPartnerId: Number(partnerId),
        settledAmount: Number(settledAmount),
        settlementMethod: method,
        settlementReferenceExternal: extRef.trim() || null,
      });
      setFeedback(`Settlement ${created.settlementReference} verified and allocated cleanly.`);
      setSettledAmount('');
      setExtRef('');
      loadData();
    } catch (err) {
      setError(err?.message || 'Unable to record COD settlement.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DashboardLayout
      title="COD Partner Settlements"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'COD Settlements' }]}
      navItems={ADMIN_NAV}
    >
      <div className="space-y-6">
        <form onSubmit={handleSettle} className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-xs space-y-4">
          <div className="flex items-center gap-2">
            <IndianRupee className="h-5 w-5 text-primary" />
            <h2 className="font-display text-lg font-bold text-dark">Record Verified Partner COD Handover</h2>
          </div>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-4 text-sm">
            <select
              required
              value={partnerId}
              onChange={(e) => {
                const val = e.target.value;
                setPartnerId(val);
                const chosen = partners.find((p) => String(p.profileId) === val);
                if (chosen) setSettledAmount(String(chosen.unsettledCodAmount || ''));
              }}
              className="rounded-xl border border-gray-200 px-3 py-2"
            >
              <option value="">Select Partner</option>
              {partners.map((p) => (
                <option key={p.profileId} value={p.profileId}>
                  {p.fullName} (Unsettled: {formatCurrency(p.unsettledCodAmount)})
                </option>
              ))}
            </select>
            <input
              type="number"
              step="0.01"
              min="0.01"
              required
              placeholder="Settled Amount (INR)"
              value={settledAmount}
              onChange={(e) => setSettledAmount(e.target.value)}
              className="rounded-xl border border-gray-200 px-3 py-2"
            />
            <select
              value={method}
              onChange={(e) => setMethod(e.target.value)}
              className="rounded-xl border border-gray-200 px-3 py-2"
            >
              <option value="CASH">Cash Counter Deposit</option>
              <option value="BANK_TRANSFER">NEFT / IMPS Bank Transfer</option>
              <option value="UPI">Mandi UPI Deposit</option>
            </select>
            <input
              type="text"
              placeholder="Deposit Slip / UTR (Optional)"
              value={extRef}
              onChange={(e) => setExtRef(e.target.value)}
              className="rounded-xl border border-gray-200 px-3 py-2"
            />
          </div>
          <div className="flex justify-end">
            <button
              type="submit"
              disabled={submitting || !partnerId}
              className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-50"
            >
              {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : <CheckCircle2 className="h-4 w-4" />}
              Verify &amp; Settle Partner COD
            </button>
          </div>
        </form>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {loading ? (
          <LoadingSpinner label="Loading unsettled COD collections..." />
        ) : (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-3">
              <h3 className="font-display text-base font-bold text-dark">Unsettled COD Collections ({unsettled.length})</h3>
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-gray-200 text-xs">
                  <thead className="bg-surface text-left font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-3 py-2">Partner</th>
                      <th className="px-3 py-2">Order / Track</th>
                      <th className="px-3 py-2 text-right">Amount</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {unsettled.map((c) => (
                      <tr key={c.id}>
                        <td className="px-3 py-2 font-semibold">{c.deliveryPartnerName}</td>
                        <td className="px-3 py-2">{c.orderNumber}</td>
                        <td className="px-3 py-2 text-right font-bold text-amber-800">{formatCurrency(c.collectedAmount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-3">
              <h3 className="font-display text-base font-bold text-dark">Settlement History</h3>
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-gray-200 text-xs">
                  <thead className="bg-surface text-left font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-3 py-2">Reference</th>
                      <th className="px-3 py-2">Partner</th>
                      <th className="px-3 py-2">Status</th>
                      <th className="px-3 py-2 text-right">Settled</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {settlements.map((s) => (
                      <tr key={s.id}>
                        <td className="px-3 py-2 font-mono font-bold text-primary">{s.settlementReference}</td>
                        <td className="px-3 py-2">{s.deliveryPartnerName}</td>
                        <td className="px-3 py-2"><OrderStatusBadge status={s.status} /></td>
                        <td className="px-3 py-2 text-right font-bold">{formatCurrency(s.settledAmount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
            </div>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
