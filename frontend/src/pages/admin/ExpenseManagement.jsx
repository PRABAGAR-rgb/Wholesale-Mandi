import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, PlusCircle, RotateCcw, Wallet, XCircle } from 'lucide-react';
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

export default function ExpenseManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [categories, setCategories] = useState([]);
  const [expenses, setExpenses] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  // Create form
  const [categoryId, setCategoryId] = useState('');
  const [amount, setAmount] = useState('');
  const [expenseDate, setExpenseDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [paymentMethod, setPaymentMethod] = useState('CASH');
  const [description, setDescription] = useState('');
  const [receiptUrl, setReceiptUrl] = useState('');
  const [submitForApproval, setSubmitForApproval] = useState(true);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [catList, expRes] = await Promise.all([
        erpService.listExpenseCategories(true),
        erpService.listExpenses({ status: statusFilter || undefined, page, size: 15 }),
      ]);
      setCategories(catList);
      if (!categoryId && catList[0]?.id) setCategoryId(String(catList[0].id));
      setExpenses(expRes?.content || []);
      setTotalPages(expRes?.totalPages || 0);
      setTotalElements(expRes?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load operating expenses.');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page, categoryId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    setFeedback('');
    try {
      const created = await erpService.createExpense({
        categoryId: Number(categoryId),
        amount: Number(amount),
        expenseDate,
        paymentMethod,
        description: description.trim(),
        receiptUrl: receiptUrl.trim() || null,
        submitForApproval,
      });
      setFeedback(`Expense ${created.expenseReference} recorded (${created.approvalStatus}).`);
      setAmount('');
      setDescription('');
      setReceiptUrl('');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to create expense.');
    }
  };

  const runAction = async (fn, msg) => {
    setError('');
    setFeedback('');
    try {
      await fn();
      setFeedback(msg);
      await loadData();
    } catch (err) {
      setError(err?.message || 'Expense action failed.');
    }
  };

  return (
    <DashboardLayout
      title="Business Operating Expenses"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Finance' }, { label: 'Expenses' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        <form onSubmit={handleCreate} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
          <h2 className="font-display text-lg font-bold text-dark">Record Operating Expense</h2>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div>
              <label className="block text-xs font-semibold text-dark">Expense Category *</label>
              <select
                value={categoryId}
                onChange={(e) => setCategoryId(e.target.value)}
                required
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>{c.name}</option>
                ))}
              </select>
            </div>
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
              <label className="block text-xs font-semibold text-dark">Expense Date</label>
              <input
                type="date"
                value={expenseDate}
                onChange={(e) => setExpenseDate(e.target.value)}
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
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

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-semibold text-dark">Description *</label>
              <input
                type="text"
                required
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Mandi stall rent, cold storage electricity bill, loader wages..."
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-dark">Receipt Attachment URL (Optional)</label>
              <input
                type="text"
                value={receiptUrl}
                onChange={(e) => setReceiptUrl(e.target.value)}
                placeholder="https://... or internal voucher ref"
                className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <label className="inline-flex items-center gap-2 text-xs font-semibold text-dark">
              <input
                type="checkbox"
                checked={submitForApproval}
                onChange={(e) => setSubmitForApproval(e.target.checked)}
              />
              Submit immediately for approval
            </label>
            <Button type="submit" size="sm">
              <PlusCircle className="h-4 w-4" /> Save Expense
            </Button>
          </div>
        </form>

        <div className="flex justify-end">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
          >
            <option value="">All Approval Statuses</option>
            <option value="DRAFT">DRAFT</option>
            <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
            <option value="APPROVED">APPROVED</option>
            <option value="REJECTED">REJECTED</option>
            <option value="REVERSED">REVERSED</option>
          </select>
        </div>

        {loading ? (
          <LoadingSpinner label="Loading operating expenses..." />
        ) : expenses.length === 0 ? (
          <EmptyState icon={Wallet} title="No operating expenses found" description="Record operating costs such as warehouse rent, transport, or utilities above." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Ref / Date</th>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3">Description</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {expenses.map((exp) => (
                  <tr key={exp.id}>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-mono font-bold text-primary">{exp.expenseReference}</p>
                      <p className="text-muted">{exp.expenseDate}</p>
                    </td>
                    <td className="px-4 py-3 font-semibold text-dark">{exp.categoryName}</td>
                    <td className="px-4 py-3 text-xs text-muted">
                      {exp.description}
                      <p className="text-[11px]">By {exp.createdByName} · {exp.paymentMethod}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-0.5 font-semibold text-primary">
                        {exp.approvalStatus}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(exp.amount)}</td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        {exp.approvalStatus === 'PENDING_APPROVAL' && (
                          <>
                            <button
                              type="button"
                              onClick={() => runAction(() => erpService.approveExpense(exp.id), `Approved ${exp.expenseReference}.`)}
                              className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                            >
                              <CheckCircle2 className="h-3.5 w-3.5" /> Approve
                            </button>
                            <button
                              type="button"
                              onClick={() => runAction(() => erpService.rejectExpense(exp.id, 'Rejected by approver'), `Rejected ${exp.expenseReference}.`)}
                              className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2.5 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                            >
                              <XCircle className="h-3.5 w-3.5" /> Reject
                            </button>
                          </>
                        )}
                        {exp.approvalStatus === 'APPROVED' && (
                          <button
                            type="button"
                            onClick={() => runAction(() => erpService.reverseExpense(exp.id, 'Reversed after review'), `Reversed ${exp.expenseReference}.`)}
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
      </div>
    </DashboardLayout>
  );
}
