import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Download, Mail } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { invoiceService } from '../../services/invoiceService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';

export default function InvoiceDetails({ adminView = false }) {
  const { id } = useParams();
  const [invoice, setInvoice] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadInvoice = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await invoiceService.getInvoiceById(id);
      setInvoice(data);
    } catch (err) {
      setError(err?.message || 'Unable to load invoice details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadInvoice();
  }, [loadInvoice]);

  const handleDownload = async () => {
    try {
      const blob = await invoiceService.downloadInvoicePdf(id);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${(invoice?.invoiceNumber || 'invoice').replace(/[^A-Za-z0-9._-]/g, '_')}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.message || 'Unable to download PDF.');
    }
  };

  const handleEmail = async () => {
    setFeedback('');
    try {
      await invoiceService.emailInvoice(id);
      setFeedback('Invoice emailed successfully.');
    } catch (err) {
      setError(err?.message || 'Failed to email invoice.');
    }
  };

  return (
    <DashboardLayout
      title={invoice ? `Invoice ${invoice.invoiceNumber}` : 'Invoice Details'}
      roleLabel={adminView ? 'Administrator' : 'Wholesale Buyer'}
      breadcrumbs={[
        { label: adminView ? 'Invoices' : 'My Invoices', to: adminView ? ROUTES.ADMIN_INVOICES : ROUTES.CUSTOMER_INVOICES },
        { label: invoice?.invoiceNumber || `#${id}` },
      ]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading wholesale invoice..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadInvoice} />
      ) : invoice ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <Link
              to={adminView ? ROUTES.ADMIN_INVOICES : ROUTES.CUSTOMER_INVOICES}
              className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline"
            >
              <ArrowLeft className="h-4 w-4" /> Back to Invoices
            </Link>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={handleEmail}
                className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2 text-xs font-semibold text-primary"
              >
                <Mail className="h-4 w-4" /> Email Invoice
              </button>
              <button
                type="button"
                onClick={handleDownload}
                className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
              >
                <Download className="h-4 w-4" /> Download A4 PDF
              </button>
            </div>
          </div>

          {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}

          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-6">
            <div className="flex flex-wrap items-start justify-between gap-4 border-b border-gray-100 pb-5">
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-primary">
                  {String(invoice.documentType).replace(/_/g, ' ')}
                </p>
                <h2 className="mt-1 font-display text-2xl font-bold text-dark">{invoice.invoiceNumber}</h2>
                <p className="text-xs text-muted">
                  Seller: {invoice.businessName} {invoice.businessGstin ? `· GSTIN: ${invoice.businessGstin}` : '· GST Unregistered'}
                </p>
                <p className="text-xs text-muted">{invoice.businessAddress}</p>
              </div>
              <div className="text-right text-sm space-y-1">
                <OrderStatusBadge status={invoice.paymentStatus} />
                <p className="text-xs text-muted">Invoice Date: <strong className="text-dark">{invoice.invoiceDate}</strong></p>
                <p className="text-xs text-muted">Order #: <strong className="text-dark">{invoice.orderNumber}</strong></p>
                <p className="text-xs text-muted">Place of Supply: <strong className="text-dark">{invoice.placeOfSupply || 'Local'}</strong></p>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 text-xs sm:grid-cols-2">
              <div className="rounded-xl bg-surface p-4">
                <p className="font-bold uppercase text-muted">Billed To</p>
                <p className="mt-1 font-semibold text-dark">{invoice.customerBusinessName || invoice.customerName}</p>
                {invoice.customerGstin && <p className="text-muted">Buyer GSTIN: {invoice.customerGstin}</p>}
                <p className="mt-1 text-muted whitespace-pre-line">{invoice.billingAddress}</p>
              </div>
              <div className="rounded-xl bg-surface p-4">
                <p className="font-bold uppercase text-muted">Shipped To</p>
                <p className="mt-1 text-muted whitespace-pre-line">{invoice.deliveryAddress}</p>
              </div>
            </div>

            <div className="overflow-x-auto rounded-xl border border-gray-200">
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-surface text-left font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-3 py-2.5">Product</th>
                    <th className="px-3 py-2.5">HSN</th>
                    <th className="px-3 py-2.5">Class</th>
                    <th className="px-3 py-2.5 text-right">Qty</th>
                    <th className="px-3 py-2.5 text-right">Rate</th>
                    <th className="px-3 py-2.5 text-right">Taxable</th>
                    <th className="px-3 py-2.5 text-right">GST%</th>
                    <th className="px-3 py-2.5 text-right">Line Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(invoice.items || []).map((item) => (
                    <tr key={item.id}>
                      <td className="px-3 py-2.5 font-semibold text-dark">{item.productName}</td>
                      <td className="px-3 py-2.5 text-muted">{item.hsnCode || '-'}</td>
                      <td className="px-3 py-2.5 text-muted">{item.taxClassification}</td>
                      <td className="px-3 py-2.5 text-right">{formatQuantity(item.quantity, item.unit)}</td>
                      <td className="px-3 py-2.5 text-right">{formatCurrency(item.unitPrice)}/{formatUnitLabel(item.unit)}</td>
                      <td className="px-3 py-2.5 text-right">{formatCurrency(item.taxableValue)}</td>
                      <td className="px-3 py-2.5 text-right">{item.gstRate}%</td>
                      <td className="px-3 py-2.5 text-right font-bold text-dark">{formatCurrency(item.lineTotal)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="flex flex-col justify-between gap-4 border-t border-gray-100 pt-4 sm:flex-row">
              <p className="max-w-md text-xs text-muted">{invoice.termsAndDeclarations}</p>
              <dl className="w-full max-w-xs space-y-1.5 text-sm">
                <div className="flex justify-between">
                  <dt className="text-muted">Taxable Value</dt>
                  <dd className="font-semibold">{formatCurrency(invoice.taxableAmount)}</dd>
                </div>
                <div className="flex justify-between text-xs text-muted">
                  <dt>CGST + SGST</dt>
                  <dd>{formatCurrency(Number(invoice.cgstAmount || 0) + Number(invoice.sgstAmount || 0))}</dd>
                </div>
                <div className="flex justify-between text-xs text-muted">
                  <dt>IGST + UTGST</dt>
                  <dd>{formatCurrency(Number(invoice.igstAmount || 0) + Number(invoice.utgstAmount || 0))}</dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-muted">Delivery Charge</dt>
                  <dd className="font-semibold">{formatCurrency(invoice.deliveryCharge)}</dd>
                </div>
                <div className="flex justify-between border-t border-gray-200 pt-2 font-display text-lg font-bold text-primary">
                  <dt>Grand Total</dt>
                  <dd>{formatCurrency(invoice.totalAmount)}</dd>
                </div>
              </dl>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
