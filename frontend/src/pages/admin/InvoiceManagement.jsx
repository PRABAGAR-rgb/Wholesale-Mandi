import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Download, Eye, Mail, Search } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { invoiceService } from '../../services/invoiceService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function InvoiceManagement() {
  const [invoices, setInvoices] = useState([]);
  const [search, setSearch] = useState('');
  const [docType, setDocType] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadInvoices = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await invoiceService.getAdminInvoices({
        search: search.trim() || undefined,
        documentType: docType || undefined,
        page,
        size: 20,
      });
      setInvoices(res?.content || []);
      setTotalPages(res?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load invoices.');
    } finally {
      setLoading(false);
    }
  }, [page, search, docType]);

  useEffect(() => {
    loadInvoices();
  }, [loadInvoices]);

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
      setError(err?.message || 'PDF download failed.');
    }
  };

  return (
    <DashboardLayout
      title="Invoices & Bills of Supply"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Invoices' }]}
      navItems={ADMIN_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4">
          <div className="relative flex-1 min-w-[200px]">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search invoice # or order #..."
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <select
            value={docType}
            onChange={(e) => {
              setDocType(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Document Types</option>
            <option value="TAX_INVOICE">GST Tax Invoice</option>
            <option value="BILL_OF_SUPPLY">Bill of Supply</option>
            <option value="INVOICE_CUM_BILL_OF_SUPPLY">Invoice-cum-Bill of Supply</option>
            <option value="COMMERCIAL_INVOICE">Commercial Invoice</option>
          </select>
        </div>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadInvoices} />}

        {loading ? (
          <LoadingSpinner label="Loading invoices..." />
        ) : (
          <div className="space-y-4">
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Invoice / Order</th>
                    <th className="px-4 py-3">Buyer</th>
                    <th className="px-4 py-3">Document Type</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Total</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {invoices.map((inv) => (
                    <tr key={inv.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-bold text-primary">{inv.invoiceNumber}</p>
                        <p className="text-muted">{inv.orderNumber} · {inv.invoiceDate}</p>
                      </td>
                      <td className="px-4 py-3 text-xs font-semibold">{inv.customerBusinessName || inv.customerName}</td>
                      <td className="px-4 py-3 text-xs text-muted">{String(inv.documentType).replace(/_/g, ' ')}</td>
                      <td className="px-4 py-3"><OrderStatusBadge status={inv.paymentStatus} /></td>
                      <td className="px-4 py-3 text-right font-bold">{formatCurrency(inv.totalAmount)}</td>
                      <td className="px-4 py-3 text-right">
                        <div className="inline-flex gap-1.5">
                          <Link
                            to={`/admin/invoices/${inv.id}`}
                            className="inline-flex items-center gap-1 rounded-lg border border-gray-200 px-2.5 py-1 text-xs font-semibold"
                          >
                            <Eye className="h-3.5 w-3.5" /> View
                          </Link>
                          <button
                            type="button"
                            onClick={() => handleDownload(inv)}
                            className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white"
                          >
                            <Download className="h-3.5 w-3.5" /> PDF
                          </button>
                          <button
                            type="button"
                            onClick={async () => {
                              await invoiceService.emailInvoice(inv.id);
                              setFeedback(`Emailed ${inv.invoiceNumber} to buyer.`);
                            }}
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
        )}
      </div>
    </DashboardLayout>
  );
}
