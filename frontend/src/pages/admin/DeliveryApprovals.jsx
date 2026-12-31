import { useCallback, useEffect, useState } from 'react';
import { Check, Truck, X } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import { adminService } from '../../services/adminService';
import { useAuth } from '../../hooks/useAuth';
import ProfileAvatar from '../../components/profile/ProfileAvatar';

export default function DeliveryApprovals() {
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
      const res = await adminService.getPendingDeliveryPartners(0, 25);
      setApplications(res?.data?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load pending delivery partner applications.');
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
      await adminService.approveDeliveryPartner(id, 'Approved by administrator');
      await loadPending();
    } catch (err) {
      setError(err?.message || 'Unable to approve delivery partner.');
    } finally {
      setProcessingId(null);
    }
  };

  const handleReject = async () => {
    if (!rejectTarget || !rejectReason.trim()) return;
    setProcessingId(rejectTarget.id);
    setError('');
    try {
      await adminService.rejectDeliveryPartner(rejectTarget.id, rejectReason.trim());
      setRejectTarget(null);
      setRejectReason('');
      await loadPending();
    } catch (err) {
      setError(err?.message || 'Unable to reject delivery partner.');
    } finally {
      setProcessingId(null);
    }
  };

  return (
    <DashboardLayout
      title="Delivery Partner Approvals"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Delivery Approvals' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        {error && <ErrorMessage message={error} onRetry={loadPending} />}

        {loading ? (
          <LoadingSpinner label="Loading pending delivery partner applications..." />
        ) : applications.length === 0 ? (
          <EmptyState
            icon={Truck}
            title="No pending delivery partner applications"
            description="All submitted delivery partner applications have been reviewed."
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
                    <div className="flex items-center gap-3">
                      <ProfileAvatar src={app.profileImageUrl} fullName={app.fullName} size="md" />
                      <div>
                        <h2 className="font-display text-lg font-bold text-dark">
                          {app.fullName}
                        </h2>
                        <p className="text-xs text-muted">
                          {app.email} · {app.phoneNumber}
                        </p>
                      </div>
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

                  <div className="mt-4 space-y-1.5 rounded-xl bg-mint-bg/50 p-3 text-xs text-dark">
                    <p>
                      <strong>Vehicle Type:</strong> {app.vehicleType}
                    </p>
                    <p>
                      <strong>Vehicle Number:</strong> {app.vehicleNumber}
                    </p>
                  </div>
                </div>

                <div className="mt-5 flex flex-wrap gap-2.5">
                  <button
                    type="button"
                    disabled={!app.emailVerified || processingId === app.id}
                    onClick={() => handleApprove(app.id)}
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
        title="Reject Delivery Partner"
        message={`Provide a rejection reason for ${rejectTarget?.fullName}:`}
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
