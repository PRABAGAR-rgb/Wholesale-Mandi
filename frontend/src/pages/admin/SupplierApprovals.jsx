import { useCallback, useEffect, useState } from 'react';
import { Check, UserCheck, X } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import { adminService } from '../../services/adminService';
import { useAuth } from '../../hooks/useAuth';

export default function SupplierApprovals() {
  const { roles } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles);

  const [applications, setApplications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [rejectTarget, setRejectTarget] = useState(null);
  const [rejectReason, setRejectReason] = useState('');
  const [processingId, setProcessingId] = useState(null);

  const loadPending = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await adminService.getPendingSuppliers(0, 25);
      setApplications(res?.data?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load pending supplier applications.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadPending();
  }, [loadPending]);

  const handleApprove = async (id) => {
    setProcessingId(id);
    setError('');
    try {
      await adminService.approveSupplier(id, 'Approved by administrator');
      await loadPending();
    } catch (err) {
      setError(err?.message || 'Unable to approve supplier.');
    } finally {
      setProcessingId(null);
    }
  };

  const handleReject = async () => {
    if (!rejectTarget || !rejectReason.trim()) return;
    setProcessingId(rejectTarget.id);
    setError('');
    try {
      await adminService.rejectSupplier(rejectTarget.id, rejectReason.trim());
      setRejectTarget(null);
      setRejectReason('');
      await loadPending();
    } catch (err) {
      setError(err?.message || 'Unable to reject supplier.');
    } finally {
      setProcessingId(null);
    }
  };

  return (
    <DashboardLayout
      title="Supplier Approvals"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Supplier Approvals' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        {error && <ErrorMessage message={error} onRetry={loadPending} />}

        {loading ? (
          <LoadingSpinner label="Loading pending supplier applications..." />
        ) : applications.length === 0 ? (
          <EmptyState
            icon={UserCheck}
            title="No pending supplier applications"
            description="All submitted wholesale supplier applications have been reviewed."
          />
        ) : (
          <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
            {applications.map((app) => (
              <div
                key={app.id}
                className="flex flex-col justify-between rounded-2xl border border-gray-100 bg-white p-6 shadow-sm"
              >
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h2 className="font-display text-lg font-bold text-dark">
                        {app.supplierName}
                      </h2>
                      <p className="text-xs text-muted">
                        {app.fullName} · {app.email} · {app.phoneNumber}
                      </p>
                    </div>
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                        app.emailVerified
                          ? 'bg-emerald-50 text-emerald-700'
                          : 'bg-amber-50 text-amber-800'
                      }`}
                    >
                      {app.emailVerified ? 'Email Verified' : 'Email Unverified'}
                    </span>
                  </div>

                  {app.farmName && (
                    <p className="mt-3 text-xs text-dark">
                      <strong>Farm:</strong> {app.farmName}
                    </p>
                  )}
                  {app.gstNumber && (
                    <p className="mt-1 text-xs text-dark">
                      <strong>GST:</strong> {app.gstNumber}
                    </p>
                  )}
                  <p className="mt-3 rounded-xl bg-mint-bg/50 p-3 text-xs leading-relaxed text-dark">
                    {app.description}
                  </p>
                </div>

                <div className="mt-5 flex flex-wrap gap-2.5">
                  <button
                    type="button"
                    disabled={!app.emailVerified || processingId === app.id}
                    onClick={() => handleApprove(app.id)}
                    title={
                      app.emailVerified
                        ? 'Approve supplier account'
                        : 'Supplier must verify email before approval'
                    }
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-50 cursor-pointer"
                  >
                    <Check className="h-4 w-4" aria-hidden="true" />
                    Approve
                  </button>
                  <button
                    type="button"
                    disabled={processingId === app.id}
                    onClick={() => setRejectTarget(app)}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl border border-red-200 bg-red-50 px-4 py-2 text-xs font-semibold text-danger hover:bg-red-100 disabled:opacity-50 cursor-pointer"
                  >
                    <X className="h-4 w-4" aria-hidden="true" />
                    Reject
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <ConfirmDialog
        open={Boolean(rejectTarget)}
        title="Reject Supplier Application"
        message={`Provide a clear rejection reason for ${rejectTarget?.supplierName}:`}
        confirmLabel="Reject Application"
        variant="danger"
        loading={Boolean(processingId)}
        onConfirm={handleReject}
        onCancel={() => {
          setRejectTarget(null);
          setRejectReason('');
        }}
      >
        <textarea
          rows={3}
          value={rejectReason}
          onChange={(e) => setRejectReason(e.target.value)}
          placeholder="Rejection reason (required)"
          className="w-full rounded-xl border border-gray-200 p-3 text-sm focus:border-danger focus:outline-none"
        />
      </ConfirmDialog>
    </DashboardLayout>
  );
}
