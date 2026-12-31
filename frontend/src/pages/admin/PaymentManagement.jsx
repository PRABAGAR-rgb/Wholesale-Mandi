import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, RotateCcw, Wallet } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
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

export default function PaymentManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [tab, setTab] = useState('PAYMENTS');
  const [payments, setPayments] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [aging, setAging] = useState(null);
  const [agingPartyType, setAgingPartyType] = useState('CUSTOMER');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  // Form
  const [partyType, setPartyType] = useState('CUSTOMER');
  const [partyId, setPartyId] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('BANK_TRANSFER');
  const [amount, setAmount] = useState('');
  const [paymentDate, setPaymentDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [externalReference, setExternalReference] = useState('');
  const [notes, setNotes] = useState('');
  const [confirmImmediately, setConfirmImmediately] = useState(true);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [payRes, custRes, supRes, agingRes] = await Promise.all([
        erpService.listPayments({ page, size: 15 }),
        erpService.listCrmCustomers({ size: 100 }),
        erpService.listCrmSuppliers({ size: 100 }),
        erpService.getAgingReport(agingPartyType),
      ]);
      setPayments(payRes?.content || []);
      setTotalPages(payRes?.totalPages || 0);
      setTotalElements(payRes?.totalElements || 0);
      const custList = custRes?.content || [];
      const supList = supRes?.content || [];
      setCustomers(custList);
      setSuppliers(supList);
      setAging(agingRes);
    } catch (err) {
      setError(err?.message || 'Unable to load payment records.');
    } finally {
      setLoading(false);
    }
  }, [page, agingPartyType]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleRecordPayment = async (e) => {
    e.preventDefault();
    if (!partyId) {
      setError('Select a customer or supplier.');
      return;
    }
    setError('');
    setFeedback('');
    try {
      const created = await erpService.recordPayment({
        partyType,
        customerId: partyType === 'CUSTOMER' ? Number(partyId) : null,
        supplierId: partyType === 'SUPPLIER' ? Number(partyId) : null,
        paymentMethod,
        amount: Number(amount),
        paymentDate,
        externalReference: externalReference.trim() || null,
        notes: notes.trim() || null,
        confirmImmediately,
      });
      setFeedback(`Payment ${created.paymentReference} recorded (${created.verificationStatus}).`);
      setAmount('');
      setExternalReference('');
      setNotes('');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to record manual payment.');
    }
  };

  const handleConfirm = async (id) => {
    setError('');
    setFeedback('');
    try {
      await erpService.confirmPayment(id);
      setFeedback('Payment confirmed and ledger updated.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to confirm payment.');
    }
  };

  const handleReverse = async (id) => {
    setError('');
    setFeedback('');
    try {
      await erpService.reversePayment(id, 'Reversed via Payment Console');
      setFeedback('Payment reversed via compensating ledger entry.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to reverse payment.');
    }
  };

  const agingChartData = aging
    ? [
        { bucket: 'Not Yet Due', amount: Number(aging.notYetDue || 0) },
        { bucket: '1–15 Days', amount: Number(aging.days1To15 || 0) },
        { bucket: '16–30 Days', amount: Number(aging.days16To30 || 0) },
        { bucket: '31–60 Days', amount: Number(aging.days31To60 || 0) },
        { bucket: '60+ Days', amount: Number(aging.over60Days || 0) },
      ]
    : [];

  return (
    <DashboardLayout
      title="Manual Payments & Aging Report"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Finance' }, { label: 'Payments' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setTab('PAYMENTS')}
            className={`rounded-xl px-4 py-2 text-sm font-semibold ${
              tab === 'PAYMENTS' ? 'bg-primary text-white' : 'border border-gray-200 bg-white text-dark'
            }`}
          >
            Record &amp; Track Payments
          </button>
          <button
            type="button"
            onClick={() => setTab('AGING')}
            className={`rounded-xl px-4 py-2 text-sm font-semibold ${
              tab === 'AGING' ? 'bg-primary text-white' : 'border border-gray-200 bg-white text-dark'
            }`}
          >
            Receivables &amp; Payables Aging
          </button>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {tab === 'PAYMENTS' ? (
          <>
            <form onSubmit={handleRecordPayment} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
              <h2 className="font-display text-lg font-bold text-dark">Record Offline / Manual Wholesale Payment</h2>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
                <div>
                  <label className="block text-xs font-semibold text-dark">Party Type</label>
                  <select
                    value={partyType}
                    onChange={(e) => {
                      setPartyType(e.target.value);
                      setPartyId('');
                    }}
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  >
                    <option value="CUSTOMER">Customer Receipt</option>
                    <option value="SUPPLIER">Supplier Payout</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-dark">
                    {partyType === 'CUSTOMER' ? 'Customer *' : 'Supplier *'}
                  </label>
                  <select
                    value={partyId}
                    onChange={(e) => setPartyId(e.target.value)}
                    required
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  >
                    <option value="">Select party...</option>
                    {partyType === 'CUSTOMER'
                      ? customers.map((c) => (
                          <option key={c.customerId} value={c.customerId}>
                            {c.businessName || c.fullName} ({c.email})
                          </option>
                        ))
                      : suppliers.map((s) => (
                          <option key={s.supplierId} value={s.supplierId}>
                            {s.supplierName} ({s.email})
                          </option>
                        ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-dark">Payment Method</label>
                  <select
                    value={paymentMethod}
                    onChange={(e) => setPaymentMethod(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  >
                    <option value="CASH">CASH</option>
                    <option value="BANK_TRANSFER">BANK_TRANSFER</option>
                    <option value="UPI_MANUAL">UPI_MANUAL</option>
                    <option value="CHEQUE">CHEQUE</option>
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
                <div>
                  <label className="block text-xs font-semibold text-dark">Amount (Rs.) *</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0.01"
                    required
                    value={amount}
                    onChange={(e) => setAmount(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-dark">Payment Date</label>
                  <input
                    type="date"
                    value={paymentDate}
                    onChange={(e) => setPaymentDate(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-dark">External / Bank Ref #</label>
                  <input
                    type="text"
                    value={externalReference}
                    onChange={(e) => setExternalReference(e.target.value)}
                    placeholder="NEFT / UTR / Cheque No..."
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-dark">Notes</label>
                  <input
                    type="text"
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    placeholder="Settlement remark..."
                    className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-3">
                <label className="inline-flex items-center gap-2 text-xs font-semibold text-dark">
                  <input
                    type="checkbox"
                    checked={confirmImmediately}
                    onChange={(e) => setConfirmImmediately(e.target.checked)}
                  />
                  Confirm &amp; post to ledger immediately
                </label>
                <Button type="submit" size="sm">
                  <Wallet className="h-4 w-4" /> Record Payment
                </Button>
              </div>
            </form>

            {loading ? (
              <LoadingSpinner label="Loading payment register..." />
            ) : payments.length === 0 ? (
              <EmptyState icon={Wallet} title="No manual payments recorded" description="Record customer receipts or supplier payouts above." />
            ) : (
              <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
                <table className="min-w-full divide-y divide-gray-200 text-sm">
                  <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-4 py-3">Ref / Date</th>
                      <th className="px-4 py-3">Party</th>
                      <th className="px-4 py-3">Method / Ext Ref</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Amount</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {payments.map((p) => (
                      <tr key={p.id}>
                        <td className="px-4 py-3 text-xs">
                          <p className="font-mono font-bold text-primary">{p.paymentReference}</p>
                          <p className="text-muted">{p.paymentDate}</p>
                        </td>
                        <td className="px-4 py-3">
                          <p className="font-semibold text-dark">
                            {p.partyType === 'CUSTOMER' ? p.customerName : p.supplierName}
                          </p>
                          <p className="text-xs text-muted">{p.partyType}</p>
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <p className="font-semibold">{p.paymentMethod}</p>
                          <p className="text-muted">{p.externalReference || 'No ref'}</p>
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                            {p.verificationStatus}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-right font-bold">{formatCurrency(p.amount)}</td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex gap-1.5">
                            {p.verificationStatus === 'PENDING_VERIFICATION' && (
                              <button
                                type="button"
                                onClick={() => handleConfirm(p.id)}
                                className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                              >
                                <CheckCircle2 className="h-3.5 w-3.5" /> Confirm
                              </button>
                            )}
                            {p.verificationStatus !== 'REVERSED' && (
                              <button
                                type="button"
                                onClick={() => handleReverse(p.id)}
                                className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2.5 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                              >
                                <RotateCcw className="h-3.5 w-3.5" /> Reverse
                              </button>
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
          </>
        ) : (
          <div className="space-y-6 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="font-display text-lg font-bold text-dark">Payment Aging Breakdown</h2>
                <p className="text-xs text-muted">
                  Total Outstanding: <strong>{formatCurrency(aging?.totalOutstanding)}</strong>
                </p>
              </div>
              <select
                value={agingPartyType}
                onChange={(e) => setAgingPartyType(e.target.value)}
                className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="CUSTOMER">Customer Receivables</option>
                <option value="SUPPLIER">Supplier Payables</option>
              </select>
            </div>

            <div className="h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={agingChartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                  <XAxis dataKey="bucket" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip formatter={(val) => formatCurrency(val)} />
                  <Bar dataKey="amount" fill="#166534" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>

            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-surface text-left font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-3 py-2">Party</th>
                    <th className="px-3 py-2">Ref #</th>
                    <th className="px-3 py-2">Due Date</th>
                    <th className="px-3 py-2">Bucket</th>
                    <th className="px-3 py-2 text-right">Amount</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(aging?.rows || []).map((r, i) => (
                    <tr key={i}>
                      <td className="px-3 py-2 font-semibold text-dark">{r.partyName}</td>
                      <td className="px-3 py-2 font-mono">{r.referenceNumber}</td>
                      <td className="px-3 py-2">{r.dueDate || '—'}</td>
                      <td className="px-3 py-2 font-semibold text-primary">{r.agingBucket}</td>
                      <td className="px-3 py-2 text-right font-bold">{formatCurrency(r.outstandingAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
