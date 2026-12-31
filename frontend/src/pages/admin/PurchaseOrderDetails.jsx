import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, PackageCheck, Send, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function PurchaseOrderDetails() {
  const { id } = useParams();
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [po, setPo] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadPo = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await erpService.getPurchase(id);
      setPo(data);
    } catch (err) {
      setError(err?.message || 'Unable to load purchase order details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadPo();
  }, [loadPo]);

  const handleAction = async (fn, msg) => {
    setFeedback('');
    setError('');
    try {
      const updated = await fn();
      setPo(updated);
      setFeedback(msg);
    } catch (err) {
      setError(err?.message || 'Purchase order transition failed.');
    }
  };

  return (
    <DashboardLayout
      title={po ? `Purchase Order ${po.poNumber}` : 'Purchase Order Details'}
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Purchase Orders', to: ROUTES.ADMIN_PURCHASES }, { label: `#${id}` }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading purchase order..." />
      ) : error && !po ? (
        <ErrorMessage message={error} onRetry={loadPo} />
      ) : po ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <div>
              <Link to={ROUTES.ADMIN_PURCHASES} className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
                <ArrowLeft className="h-3.5 w-3.5" /> Back to Purchase Orders
              </Link>
              <div className="mt-2 flex flex-wrap items-center gap-2.5">
                <h2 className="font-display text-2xl font-bold text-dark">{po.poNumber}</h2>
                <span className="rounded-full bg-mint-bg px-3 py-1 text-xs font-bold text-primary">
                  {String(po.purchaseStatus).replace(/_/g, ' ')}
                </span>
                <span className="rounded-full bg-surface px-3 py-1 text-xs font-semibold text-dark">
                  Payment: {po.paymentStatus}
                </span>
              </div>
              <p className="mt-1 text-xs text-muted">
                Supplier: <strong>{po.supplierName}</strong> · Purchase Date: {po.purchaseDate} · ETA: {po.expectedDeliveryDate || 'Not set'}
              </p>
            </div>
            <div className="text-right">
              <p className="text-xs text-muted">Grand Total</p>
              <p className="font-display text-2xl font-bold text-primary">{formatCurrency(po.grandTotal)}</p>
            </div>
          </div>

          {feedback && (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
              {feedback}
            </div>
          )}
          {error && <ErrorMessage message={error} />}

          {/* Action Toolbar */}
          <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
            {po.purchaseStatus === 'DRAFT' && (
              <Button size="sm" onClick={() => handleAction(() => erpService.submitPurchase(po.id), 'Purchase order submitted for approval.')}>
                Submit for Approval
              </Button>
            )}
            {po.purchaseStatus === 'PENDING_APPROVAL' && (
              <>
                <Button size="sm" onClick={() => handleAction(() => erpService.approvePurchase(po.id, { sendToSupplierImmediately: true }), 'Purchase order approved and sent to supplier.')}>
                  <CheckCircle2 className="h-4 w-4" /> Approve &amp; Send
                </Button>
                <Button size="sm" variant="danger" onClick={() => handleAction(() => erpService.rejectPurchase(po.id, 'Rejected by admin'), 'Purchase order rejected.')}>
                  <XCircle className="h-4 w-4" /> Reject
                </Button>
              </>
            )}
            {po.purchaseStatus === 'APPROVED' && (
              <Button size="sm" onClick={() => handleAction(() => erpService.sendPurchaseToSupplier(po.id), 'Purchase order sent to supplier.')}>
                <Send className="h-4 w-4" /> Send to Supplier
              </Button>
            )}
            {['APPROVED', 'SENT_TO_SUPPLIER', 'PARTIALLY_RECEIVED'].includes(po.purchaseStatus) && (
              <Button to={`${ROUTES.ADMIN_GOODS_RECEIPTS}?poId=${po.id}`} size="sm" variant="outline">
                <PackageCheck className="h-4 w-4" /> Receive Goods (GRN)
              </Button>
            )}
            {['DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'SENT_TO_SUPPLIER'].includes(po.purchaseStatus) && (
              <Button size="sm" variant="ghost" onClick={() => handleAction(() => erpService.cancelPurchase(po.id, 'Cancelled by admin'), 'Purchase order cancelled.')}>
                Cancel PO
              </Button>
            )}
          </div>

          {/* Line Items */}
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Vegetable</th>
                  <th className="px-4 py-3 text-right">Ordered</th>
                  <th className="px-4 py-3 text-right">Received</th>
                  <th className="px-4 py-3 text-right">Accepted</th>
                  <th className="px-4 py-3 text-right">Rejected</th>
                  <th className="px-4 py-3 text-right">Remaining</th>
                  <th className="px-4 py-3 text-right">Unit Cost</th>
                  <th className="px-4 py-3 text-right">Line Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {(po.items || []).map((item) => (
                  <tr key={item.id}>
                    <td className="px-4 py-3 font-semibold text-dark">
                      {item.productNameSnapshot}
                      <span className="ml-2 text-xs text-muted">{item.qualityGrade}</span>
                    </td>
                    <td className="px-4 py-3 text-right">{item.orderedQuantity} {item.purchasingUnit}</td>
                    <td className="px-4 py-3 text-right">{item.receivedQuantity}</td>
                    <td className="px-4 py-3 text-right font-semibold text-primary">{item.acceptedQuantity}</td>
                    <td className="px-4 py-3 text-right text-danger">{item.rejectedQuantity}</td>
                    <td className="px-4 py-3 text-right font-semibold">{item.remainingReceivableQuantity}</td>
                    <td className="px-4 py-3 text-right">{formatCurrency(item.unitPurchasePrice)}</td>
                    <td className="px-4 py-3 text-right font-bold">{formatCurrency(item.lineTotal)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Procurement Charges Breakdown & Audit Timeline */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-2 text-sm">
              <h3 className="font-display text-base font-bold text-dark">Procurement Breakdown</h3>
              <div className="flex justify-between"><span className="text-muted">Items Subtotal</span><span>{formatCurrency(po.subtotal)}</span></div>
              <div className="flex justify-between"><span className="text-muted">Transportation</span><span>{formatCurrency(po.transportationCharges)}</span></div>
              <div className="flex justify-between"><span className="text-muted">Loading / Unloading</span><span>{formatCurrency(Number(po.loadingCharges || 0) + Number(po.unloadingCharges || 0))}</span></div>
              <div className="flex justify-between"><span className="text-muted">Other Expenses</span><span>{formatCurrency(po.otherExpenses)}</span></div>
              <div className="flex justify-between"><span className="text-muted">Taxes</span><span>{formatCurrency(po.taxAmount)}</span></div>
              <div className="flex justify-between"><span className="text-muted">Discount</span><span>-{formatCurrency(po.discountAmount)}</span></div>
              <div className="flex justify-between border-t border-gray-200 pt-2 font-bold text-primary">
                <span>Grand Total</span><span>{formatCurrency(po.grandTotal)}</span>
              </div>
              {po.notes && <p className="pt-2 text-xs text-muted">Notes: {po.notes}</p>}
            </div>

            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
              <h3 className="font-display text-base font-bold text-dark">Workflow History</h3>
              <ul className="mt-3 space-y-2 text-xs">
                {(po.history || []).map((h) => (
                  <li key={h.id} className="rounded-lg bg-surface p-3">
                    <div className="flex justify-between font-semibold text-dark">
                      <span>{h.action} ({h.previousStatus || 'NEW'} → {h.newStatus})</span>
                      <span className="text-muted">{new Date(h.createdAt).toLocaleString()}</span>
                    </div>
                    <p className="mt-1 text-muted">{h.actorName}: {h.remarks}</p>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
