import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Clock, FileSpreadsheet, PlusCircle, ShieldAlert, Truck, UserPlus } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { orderService } from '../../services/orderService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function DeliveryManagement() {
  const [report, setReport] = useState(null);
  const [deliveries, setDeliveries] = useState([]);
  const [partners, setPartners] = useState([]);
  const [readyOrders, setReadyOrders] = useState([]);
  const [selectedOrderToDispatch, setSelectedOrderToDispatch] = useState('');
  const [assignModal, setAssignModal] = useState(null);
  const [assignPartnerId, setAssignPartnerId] = useState('');
  const [assignReason, setAssignReason] = useState('');
  const [overrideModal, setOverrideModal] = useState(null);
  const [overrideReason, setOverrideReason] = useState('');

  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [rep, delPage, partList, ordPage] = await Promise.all([
        deliveryOpsService.getDeliveryReports(),
        deliveryOpsService.getAdminDeliveries({ status: statusFilter || undefined, page, size: 20 }),
        deliveryOpsService.getAvailablePartners(),
        orderService.getAdminOrders({ page: 0, size: 30 }).catch(() => ({ content: [] })),
      ]);
      setReport(rep);
      setDeliveries(delPage?.content || []);
      setTotalPages(delPage?.totalPages || 0);
      setPartners(partList || []);
      setReadyOrders((ordPage?.content || []).filter((o) => o.deliveryMethod !== 'SELF_PICKUP' && o.orderStatus !== 'CANCELLED'));
    } catch (err) {
      setError(err?.message || 'Unable to load delivery operations.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleInitDispatch = async () => {
    if (!selectedOrderToDispatch) return;
    setError('');
    setFeedback('');
    try {
      await deliveryOpsService.createDeliveryForOrder(Number(selectedOrderToDispatch));
      setFeedback('Delivery dispatch record ready for partner assignment.');
      setSelectedOrderToDispatch('');
      loadData();
    } catch (err) {
      setError(err?.message || 'Unable to initialize dispatch.');
    }
  };

  const handleAssign = async (e) => {
    e.preventDefault();
    if (!assignModal || !assignPartnerId) return;
    try {
      await deliveryOpsService.assignDeliveryPartner(assignModal.id, {
        deliveryPartnerId: Number(assignPartnerId),
        reason: assignReason.trim() || 'Assigned via Dispatch Queue',
      });
      setAssignModal(null);
      setAssignPartnerId('');
      setAssignReason('');
      setFeedback('Delivery partner assigned cleanly.');
      loadData();
    } catch (err) {
      setError(err?.message || 'Unable to assign partner.');
    }
  };

  const handleAdminOverride = async (e) => {
    e.preventDefault();
    if (!overrideModal || !overrideReason.trim()) return;
    try {
      await deliveryOpsService.adminOverrideComplete(overrideModal.id, {
        reason: overrideReason.trim(),
      });
      setOverrideModal(null);
      setOverrideReason('');
      setFeedback('Delivery completed via audited admin override.');
      loadData();
    } catch (err) {
      setError(err?.message || 'Override failed.');
    }
  };

  return (
    <DashboardLayout
      title="Delivery Dispatch & SLA Queue"
      roleLabel="Administrator"
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Deliveries' }]}
      navItems={ADMIN_NAV}
    >
      <div className="space-y-6">
        {report && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard title="Unassigned Queue" value={report.unassignedDeliveries} subtitle="Awaiting partner" icon={Clock} tone="amber" />
            <StatCard title="Active In-Transit" value={report.activeDeliveries} subtitle={`Available Partners: ${report.availablePartners}`} icon={Truck} />
            <StatCard title="Completed / On-Time" value={`${report.completedDeliveries} (${report.onTimeDeliveryPercentage}%)`} subtitle={`Avg: ${report.averageDeliveryMinutes} mins`} icon={CheckCircle2} />
            <StatCard title="Unsettled Partner COD" value={formatCurrency(report.outstandingCodSettlements)} subtitle={`Today's COD: ${formatCurrency(report.todaysCodCollected)}`} icon={ShieldAlert} />
          </div>
        )}

        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4">
          <div className="flex flex-wrap items-center gap-2">
            <select
              value={selectedOrderToDispatch}
              onChange={(e) => setSelectedOrderToDispatch(e.target.value)}
              className="rounded-xl border border-gray-200 px-3 py-2 text-xs"
            >
              <option value="">Initialize Dispatch for Order...</option>
              {readyOrders.map((o) => (
                <option key={o.id} value={o.id}>{o.orderNumber} ({o.orderStatus})</option>
              ))}
            </select>
            <button
              type="button"
              onClick={handleInitDispatch}
              disabled={!selectedOrderToDispatch}
              className="inline-flex items-center gap-1 rounded-xl bg-primary px-3.5 py-2 text-xs font-semibold text-white disabled:opacity-50"
            >
              <PlusCircle className="h-3.5 w-3.5" /> Create Dispatch
            </button>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Link
              to={ROUTES.ADMIN_DELIVERY_REPORTS}
              className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-3.5 py-2 text-xs font-semibold text-primary hover:bg-emerald-100"
            >
              <FileSpreadsheet className="h-3.5 w-3.5" /> Partner Reports
            </Link>
            <select
              value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-xs"
          >
            <option value="">All Statuses</option>
            <option value="PENDING_ASSIGNMENT">Pending Assignment</option>
            <option value="ASSIGNED">Assigned</option>
            <option value="OUT_FOR_DELIVERY">Out For Delivery</option>
            <option value="DELIVERED">Delivered</option>
            <option value="DELIVERY_FAILED">Failed</option>
          </select>
          </div>
        </div>

        {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {loading ? (
          <LoadingSpinner label="Loading wholesale dispatch queue..." />
        ) : (
          <div className="space-y-4">
            <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-4 py-3">Tracking / Order</th>
                    <th className="px-4 py-3">Buyer / Zone</th>
                    <th className="px-4 py-3">Partner</th>
                    <th className="px-4 py-3">Weight / COD</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {deliveries.map((d) => (
                    <tr key={d.id}>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-mono font-bold text-primary">{d.trackingNumber}</p>
                        <p className="text-muted">{d.orderNumber}</p>
                      </td>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-semibold text-dark">{d.customerBusinessName || d.customerName}</p>
                        <p className="text-muted">{d.deliveryZoneName || 'Wholesale'}</p>
                      </td>
                      <td className="px-4 py-3 text-xs">
                        {d.deliveryPartnerName ? (
                          <div>
                            <p className="font-semibold text-dark">{d.deliveryPartnerName}</p>
                            <p className="text-muted">{d.vehicleInfo}</p>
                          </div>
                        ) : (
                          <span className="text-amber-700 font-semibold">Unassigned</span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-xs">
                        <p>{d.totalPackageWeightKg} kg</p>
                        {Number(d.codExpectedAmount || 0) > 0 && (
                          <p className="font-semibold text-amber-800">COD {formatCurrency(d.codExpectedAmount)}</p>
                        )}
                      </td>
                      <td className="px-4 py-3"><OrderStatusBadge status={d.deliveryStatus} /></td>
                      <td className="px-4 py-3 text-right">
                        <div className="inline-flex gap-1.5">
                          {d.deliveryStatus !== 'DELIVERED' && d.deliveryStatus !== 'CANCELLED' && (
                            <>
                              <button
                                type="button"
                                onClick={() => setAssignModal(d)}
                                className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1 text-xs font-semibold text-white"
                              >
                                <UserPlus className="h-3 w-3" /> {d.deliveryPartnerId ? 'Reassign' : 'Assign'}
                              </button>
                              <button
                                type="button"
                                onClick={() => setOverrideModal(d)}
                                className="rounded-lg border border-amber-300 bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-900"
                              >
                                Override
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
            <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
          </div>
        )}

        {assignModal && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
            <form onSubmit={handleAssign} className="w-full max-w-md rounded-2xl bg-white p-6 space-y-4">
              <h3 className="font-display text-lg font-bold">Assign Partner to {assignModal.trackingNumber}</h3>
              <select
                required
                value={assignPartnerId}
                onChange={(e) => setAssignPartnerId(e.target.value)}
                className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              >
                <option value="">Select Approved Partner</option>
                {partners.map((p) => (
                  <option key={p.profileId} value={p.profileId}>
                    {p.fullName} — {p.vehicleType} (Max {p.maxCapacityKg} kg · Active: {p.activeDeliveriesCount})
                  </option>
                ))}
              </select>
              <input
                type="text"
                value={assignReason}
                onChange={(e) => setAssignReason(e.target.value)}
                placeholder="Assignment / route note..."
                className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
              <div className="flex justify-end gap-2">
                <button type="button" onClick={() => setAssignModal(null)} className="rounded-xl border border-gray-200 px-4 py-2 text-xs font-semibold">Cancel</button>
                <button type="submit" className="rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white">Confirm Assign</button>
              </div>
            </form>
          </div>
        )}

        {overrideModal && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
            <form onSubmit={handleAdminOverride} className="w-full max-w-md rounded-2xl bg-white p-6 space-y-4">
              <h3 className="font-display text-lg font-bold text-danger">Audited OTP Override Completion</h3>
              <p className="text-xs text-muted">Complete {overrideModal.trackingNumber} without customer OTP verification. This action is permanently logged.</p>
              <textarea
                rows={3}
                required
                value={overrideReason}
                onChange={(e) => setOverrideReason(e.target.value)}
                placeholder="Mandatory business justification..."
                className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
              />
              <div className="flex justify-end gap-2">
                <button type="button" onClick={() => setOverrideModal(null)} className="rounded-xl border border-gray-200 px-4 py-2 text-xs font-semibold">Cancel</button>
                <button type="submit" className="rounded-xl bg-danger px-4 py-2 text-xs font-semibold text-white">Execute Override</button>
              </div>
            </form>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
