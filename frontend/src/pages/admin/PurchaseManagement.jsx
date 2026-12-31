import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Eye, FileSpreadsheet, PackageCheck, PlusCircle, Search, Send, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const PO_STATUSES = [
  '',
  'DRAFT',
  'PENDING_APPROVAL',
  'APPROVED',
  'SENT_TO_SUPPLIER',
  'PARTIALLY_RECEIVED',
  'RECEIVED',
  'CANCELLED',
  'REJECTED',
];

export default function PurchaseManagement() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [orders, setOrders] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [status, setStatus] = useState('');
  const [search, setSearch] = useState('');
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [poRes, repRes] = await Promise.all([
        erpService.listPurchases({ status: status || undefined, search: search.trim() || undefined, page, size: 15 }),
        erpService.getPurchaseReport().catch(() => null),
      ]);
      setOrders(poRes?.content || []);
      setTotalPages(poRes?.totalPages || 0);
      setTotalElements(poRes?.totalElements || 0);
      setReport(repRes);
    } catch (err) {
      setError(err?.message || 'Unable to load purchase orders.');
    } finally {
      setLoading(false);
    }
  }, [status, search, page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const runAction = async (fn, message) => {
    setFeedback('');
    setError('');
    try {
      await fn();
      setFeedback(message);
      await loadData();
    } catch (err) {
      setError(err?.message || 'Purchase order action failed.');
    }
  };

  return (
    <DashboardLayout
      title="Supplier Purchase Management"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Purchases' }, { label: 'Purchase Orders' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {report && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div className="rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
              <p className="text-xs font-semibold uppercase text-muted">Total Purchase Orders</p>
              <p className="mt-1 font-display text-2xl font-bold text-dark">{report.totalPurchaseOrders}</p>
            </div>
            <div className="rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
              <p className="text-xs font-semibold uppercase text-muted">Approved / Completed</p>
              <p className="mt-1 font-display text-2xl font-bold text-primary">{report.approvedOrCompletedOrders}</p>
            </div>
            <div className="rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
              <p className="text-xs font-semibold uppercase text-muted">Total Order Value</p>
              <p className="mt-1 font-display text-2xl font-bold text-dark">{formatCurrency(report.totalOrderValue)}</p>
            </div>
            <div className="rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
              <p className="text-xs font-semibold uppercase text-muted">Accepted Landed Value</p>
              <p className="mt-1 font-display text-2xl font-bold text-primary">{formatCurrency(report.totalAcceptedLandedValue)}</p>
            </div>
          </div>
        )}

        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="flex flex-wrap items-center gap-3 flex-1">
            <div className="relative min-w-[220px] flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
              <input
                type="search"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
                placeholder="Search PO number or supplier..."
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
              <option value="">All PO Statuses</option>
              {PO_STATUSES.filter(Boolean).map((s) => (
                <option key={s} value={s}>
                  {s.replace(/_/g, ' ')}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center gap-2">
            <Button to={ROUTES.ADMIN_GOODS_RECEIPTS} variant="outline" size="sm">
              <PackageCheck className="h-4 w-4" /> Goods Receipts (GRN)
            </Button>
            <Button to={ROUTES.ADMIN_CREATE_PURCHASE} variant="primary" size="sm">
              <PlusCircle className="h-4 w-4" /> Create Purchase Order
            </Button>
          </div>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {loading ? (
          <LoadingSpinner label="Loading purchase orders..." />
        ) : orders.length === 0 ? (
          <EmptyState
            icon={FileSpreadsheet}
            title="No purchase orders found"
            description="Create a wholesale supplier purchase order to procure fresh vegetables and allocate landed batch costs."
          />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase tracking-wider text-muted">
                <tr>
                  <th className="px-4 py-3">PO Number</th>
                  <th className="px-4 py-3">Supplier</th>
                  <th className="px-4 py-3">Purchase Date</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Payment</th>
                  <th className="px-4 py-3 text-right">Grand Total</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {orders.map((po) => (
                  <tr key={po.id} className="hover:bg-mint-bg/30">
                    <td className="px-4 py-3 font-bold text-primary">
                      <Link to={`/admin/purchases/${po.id}`} className="hover:underline">
                        {po.poNumber}
                      </Link>
                      <p className="text-[11px] font-normal text-muted">
                        {(po.items || []).length} line item(s)
                      </p>
                    </td>
                    <td className="px-4 py-3 font-medium text-dark">{po.supplierName}</td>
                    <td className="px-4 py-3 text-xs text-muted">
                      {po.purchaseDate}
                      {po.expectedDeliveryDate && <p>ETA: {po.expectedDeliveryDate}</p>}
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span className="rounded-full bg-mint-bg px-2.5 py-1 font-semibold text-primary">
                        {String(po.purchaseStatus).replace(/_/g, ' ')}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold text-dark">{po.paymentStatus}</td>
                    <td className="px-4 py-3 text-right font-bold text-dark">
                      {formatCurrency(po.grandTotal)}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex flex-wrap justify-end gap-1.5">
                        {po.purchaseStatus === 'DRAFT' && (
                          <button
                            type="button"
                            onClick={() => runAction(() => erpService.submitPurchase(po.id), `Submitted ${po.poNumber} for approval.`)}
                            className="rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                          >
                            Submit
                          </button>
                        )}
                        {po.purchaseStatus === 'PENDING_APPROVAL' && (
                          <>
                            <button
                              type="button"
                              onClick={() =>
                                runAction(
                                  () => erpService.approvePurchase(po.id, { sendToSupplierImmediately: true }),
                                  `Approved & sent ${po.poNumber}.`
                                )
                              }
                              className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white hover:bg-primary-dark"
                            >
                              <CheckCircle2 className="h-3.5 w-3.5" /> Approve
                            </button>
                            <button
                              type="button"
                              onClick={() =>
                                runAction(
                                  () => erpService.rejectPurchase(po.id, 'Rejected by approver'),
                                  `Rejected ${po.poNumber}.`
                                )
                              }
                              className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2.5 py-1 text-xs font-semibold text-danger hover:bg-red-50"
                            >
                              <XCircle className="h-3.5 w-3.5" /> Reject
                            </button>
                          </>
                        )}
                        {po.purchaseStatus === 'APPROVED' && (
                          <button
                            type="button"
                            onClick={() => runAction(() => erpService.sendPurchaseToSupplier(po.id), `Dispatched ${po.poNumber} to supplier.`)}
                            className="inline-flex items-center gap-1 rounded-lg border border-primary px-2.5 py-1 text-xs font-semibold text-primary hover:bg-mint-bg"
                          >
                            <Send className="h-3.5 w-3.5" /> Send
                          </button>
                        )}
                        <Link
                          to={`/admin/purchases/${po.id}`}
                          className="inline-flex items-center gap-1 rounded-lg border border-gray-200 px-2.5 py-1 text-xs font-semibold text-dark hover:border-primary hover:text-primary"
                        >
                          <Eye className="h-3.5 w-3.5" /> View
                        </Link>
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
