import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Download, Eye, FileText, Mail } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { invoiceService } from '../../services/invoiceService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function MyInvoices() {
  const [tab, setTab] = useState('invoices');
  const [invoices, setInvoices] = useState([]);
  const [creditNotes, setCreditNotes] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [invPage, cnList] = await Promise.all([
        invoiceService.getMyInvoices({ page, size: 15 }),
        invoiceService.getMyCreditNotes(),
      ]);
      setInvoices(invPage?.content || []);
      setTotalPages(invPage?.totalPages || 0);
      setCreditNotes(cnList || []);
    } catch (err) {
      setError(err?.message || 'Unable to load invoices and credit notes.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleDownload = async (inv) => {
    try {
      const blob = await invoiceService.downloadInvoicePdf(inv.id);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${inv.invoiceNumber.replace(/[^A-Za-z0-9._-]/g, '_')}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.message || 'Failed to download PDF.');
    }
  };

  const handleEmail = async (inv) => {
    setFeedback('');
    try {
      await invoiceService.emailInvoice(inv.id);
      setFeedback(`Invoice ${inv.invoiceNumber} email processed cleanly.`);
    } catch (err) {
      setError(err?.message || 'Unable to email invoice.');
    }
  };

  return (
    <DashboardLayout
      title="My Invoices & Credit Notes"
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'Customer', to: ROUTES.CUSTOMER_DASHBOARD }, { label: 'My Invoices' }]}
      navItems={CUSTOMER_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap gap-2 border-b border-gray-200 pb-3">
          <button
            type="button"
            onClick={() => setTab('invoices')}
            className={`rounded-xl px-4 py-2 text-sm font-semibold ${
              tab === 'invoices' ? 'bg-primary text-white' : 'bg-white text-dark border border-gray-200'
            }`}
          >
            Invoices &amp; Bills of Supply ({invoices.length})
          </button>
          <button
            type="button"
            onClick={() => setTab('creditNotes')}
            className={`rounded-xl px-4 py-2 text-sm font-semibold ${
              tab === 'creditNotes' ? 'bg-primary text-white' : 'bg-white text-dark border border-gray-200'
            }`}
          >
            Credit Notes ({creditNotes.length})
          </button>
        </div>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {loading ? (
          <LoadingSpinner label="Loading wholesale billing documents..." />
        ) : tab === 'invoices' ? (
          invoices.length === 0 ? (
            <EmptyState
              icon={FileText}
              title="No invoices generated yet"
              description="Invoices and Bills of Supply are automatically generated once wholesale orders are paid or billed."
            />
          ) : (
            <div className="space-y-4">
              <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
                <table className="min-w-full divide-y divide-gray-200 text-sm">
                  <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-4 py-3">Invoice Number</th>
                      <th className="px-4 py-3">Order</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">Date</th>
                      <th className="px-4 py-3">Payment</th>
                      <th className="px-4 py-3 text-right">Total</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {invoices.map((inv) => (
                      <tr key={inv.id} className="hover:bg-gray-50/70">
                        <td className="px-4 py-3 font-semibold text-primary">{inv.invoiceNumber}</td>
                        <td className="px-4 py-3 text-dark">{inv.orderNumber}</td>
                        <td className="px-4 py-3 text-xs text-muted">{String(inv.documentType).replace(/_/g, ' ')}</td>
                        <td className="px-4 py-3 text-xs text-muted">{inv.invoiceDate}</td>
                        <td className="px-4 py-3"><OrderStatusBadge status={inv.paymentStatus} /></td>
                        <td className="px-4 py-3 text-right font-bold text-dark">{formatCurrency(inv.totalAmount)}</td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <Link
                              to={`/customer/invoices/${inv.id}`}
                              className="inline-flex items-center gap-1 rounded-lg border border-gray-200 px-2.5 py-1 text-xs font-semibold text-dark hover:bg-gray-50"
                            >
                              <Eye className="h-3.5 w-3.5" /> View
                            </Link>
                            <button
                              type="button"
                              onClick={() => handleDownload(inv)}
                              className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                            >
                              <Download className="h-3.5 w-3.5" /> PDF
                            </button>
                            <button
                              type="button"
                              onClick={() => handleEmail(inv)}
                              className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-mint-bg px-2.5 py-1 text-xs font-semibold text-primary"
                            >
                              <Mail className="h-3.5 w-3.5" /> Email
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
            </div>
          )
        ) : creditNotes.length === 0 ? (
          <EmptyState icon={FileText} title="No credit notes issued" description="Refund adjustments and credit notes appear here." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Credit Note #</th>
                  <th className="px-4 py-3">Invoice</th>
                  <th className="px-4 py-3">Order</th>
                  <th className="px-4 py-3">Issue Date</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {creditNotes.map((cn) => (
                  <tr key={cn.id}>
                    <td className="px-4 py-3 font-semibold text-primary">{cn.creditNoteNumber}</td>
                    <td className="px-4 py-3">{cn.invoiceNumber}</td>
                    <td className="px-4 py-3">{cn.orderNumber}</td>
                    <td className="px-4 py-3 text-xs text-muted">{cn.issueDate}</td>
                    <td className="px-4 py-3 text-xs text-muted">{cn.reason}</td>
                    <td className="px-4 py-3 text-right font-bold text-dark">{formatCurrency(cn.totalAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
