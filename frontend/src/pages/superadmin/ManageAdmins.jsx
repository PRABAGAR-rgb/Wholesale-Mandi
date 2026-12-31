import { useCallback, useEffect, useState } from 'react';
import { Loader2, ShieldCheck, UserPlus } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { SUPER_ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import { adminService } from '../../services/adminService';
import { isValidEmail, isValidPhone } from '../../utils/validation';

export default function ManageAdmins() {
  const [admins, setAdmins] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [inviteOpen, setInviteOpen] = useState(false);
  const [inviteForm, setInviteForm] = useState({ fullName: '', email: '', phoneNumber: '' });
  const [inviteError, setInviteError] = useState('');
  const [inviteSuccess, setInviteSuccess] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [statusTarget, setStatusTarget] = useState(null);

  const loadAdmins = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await adminService.listAdmins(0, 25);
      setAdmins(res?.data?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load administrator accounts.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAdmins();
  }, [loadAdmins]);

  const handleInviteSubmit = async (e) => {
    e.preventDefault();
    setInviteError('');
    setInviteSuccess('');

    if (!inviteForm.fullName.trim() || inviteForm.fullName.trim().length < 2) {
      setInviteError('Full name is required.');
      return;
    }
    if (!isValidEmail(inviteForm.email)) {
      setInviteError('Please enter a valid email address.');
      return;
    }
    if (!isValidPhone(inviteForm.phoneNumber)) {
      setInviteError('Please enter a valid phone number.');
      return;
    }

    setSubmitting(true);
    try {
      await adminService.inviteAdmin({
        fullName: inviteForm.fullName.trim(),
        email: inviteForm.email.trim(),
        phoneNumber: inviteForm.phoneNumber.trim(),
      });
      setInviteForm({ fullName: '', email: '', phoneNumber: '' });
      setInviteOpen(false);
      setInviteSuccess('Administrator invitation created. They must activate via their single-use link.');
      await loadAdmins();
    } catch (err) {
      setInviteError(err?.message || 'Unable to invite administrator.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusConfirm = async () => {
    if (!statusTarget) return;
    setSubmitting(true);
    try {
      await adminService.updateAdminStatus(statusTarget.admin.id, {
        accountStatus: statusTarget.nextStatus,
        reason: 'Updated by Super Admin',
      });
      setStatusTarget(null);
      await loadAdmins();
    } catch (err) {
      setError(err?.message || 'Unable to update administrator status.');
      setStatusTarget(null);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DashboardLayout
      title="Manage Administrators"
      roleLabel="Super Admin"
      breadcrumbs={[{ label: 'Super Admin' }, { label: 'Administrators' }]}
      navItems={SUPER_ADMIN_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="text-sm text-muted">
            Invite new administrators via single-use activation links or suspend/reactivate existing admins.
          </p>
          <button
            type="button"
            onClick={() => {
              setInviteOpen((v) => !v);
              setInviteError('');
            }}
            className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-primary-dark cursor-pointer"
          >
            <UserPlus className="h-4 w-4" aria-hidden="true" />
            Invite Administrator
          </button>
        </div>

        {inviteSuccess && (
          <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3.5 text-sm text-primary">
            {inviteSuccess}
          </div>
        )}

        {inviteOpen && (
          <form
            onSubmit={handleInviteSubmit}
            className="space-y-4 rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm"
          >
            <h2 className="font-display text-base font-bold text-dark">
              Create Administrator Invitation
            </h2>
            {inviteError && <p className="text-xs font-medium text-danger">{inviteError}</p>}
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label htmlFor="adm-name" className="block text-xs font-semibold text-dark">
                  Full Name
                </label>
                <input
                  id="adm-name"
                  type="text"
                  value={inviteForm.fullName}
                  onChange={(e) => setInviteForm((p) => ({ ...p, fullName: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="adm-email" className="block text-xs font-semibold text-dark">
                  Email Address
                </label>
                <input
                  id="adm-email"
                  type="email"
                  value={inviteForm.email}
                  onChange={(e) => setInviteForm((p) => ({ ...p, email: e.target.value }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="adm-phone" className="block text-xs font-semibold text-dark">
                  Phone Number
                </label>
                <input
                  id="adm-phone"
                  type="tel"
                  value={inviteForm.phoneNumber}
                  onChange={(e) => setInviteForm((p) => ({ ...p, phoneNumber: e.target.value }))}
                  placeholder="+919876543210"
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
                />
              </div>
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setInviteOpen(false)}
                className="rounded-xl border border-gray-200 px-4 py-2 text-xs font-semibold text-dark hover:bg-gray-50 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
              >
                {submitting && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Send Invitation
              </button>
            </div>
          </form>
        )}

        {error && <ErrorMessage message={error} onRetry={loadAdmins} />}

        {loading ? (
          <LoadingSpinner label="Loading administrators..." />
        ) : admins.length === 0 ? (
          <EmptyState
            icon={ShieldCheck}
            title="No administrator accounts yet"
            description="Invite a business administrator using the button above."
          />
        ) : (
          <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="bg-mint-bg text-xs uppercase text-primary">
                  <tr>
                    <th className="px-5 py-3.5 font-semibold">Administrator</th>
                    <th className="px-5 py-3.5 font-semibold">Phone</th>
                    <th className="px-5 py-3.5 font-semibold">Status</th>
                    <th className="px-5 py-3.5 font-semibold">Activation</th>
                    <th className="px-5 py-3.5 font-semibold text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {admins.map((admin) => (
                    <tr key={admin.id} className="hover:bg-mint-bg/20">
                      <td className="px-5 py-3.5">
                        <p className="font-semibold text-dark">{admin.fullName}</p>
                        <p className="text-xs text-muted">{admin.email}</p>
                      </td>
                      <td className="px-5 py-3.5 text-xs text-dark">{admin.phoneNumber}</td>
                      <td className="px-5 py-3.5">
                        <span className="rounded-full bg-mint-bg px-2.5 py-0.5 text-xs font-semibold text-primary">
                          {admin.accountStatus}
                        </span>
                      </td>
                      <td className="px-5 py-3.5 text-xs text-muted">
                        {admin.emailVerified ? 'Activated' : 'Pending activation'}
                      </td>
                      <td className="px-5 py-3.5 text-right">
                        {admin.accountStatus === 'ACTIVE' ? (
                          <button
                            type="button"
                            onClick={() => setStatusTarget({ admin, nextStatus: 'SUSPENDED' })}
                            className="rounded-lg bg-red-50 px-3 py-1.5 text-xs font-semibold text-danger hover:bg-red-100 cursor-pointer"
                          >
                            Suspend
                          </button>
                        ) : admin.accountStatus === 'SUSPENDED' ? (
                          <button
                            type="button"
                            onClick={() => setStatusTarget({ admin, nextStatus: 'ACTIVE' })}
                            className="rounded-lg bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-100 cursor-pointer"
                          >
                            Reactivate
                          </button>
                        ) : (
                          <span className="text-xs text-muted">Awaiting Invite Setup</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>

      <ConfirmDialog
        open={Boolean(statusTarget)}
        title="Confirm Administrator Status Change"
        message={`Set status of ${statusTarget?.admin?.email} to ${statusTarget?.nextStatus}?`}
        confirmLabel="Confirm"
        variant={statusTarget?.nextStatus === 'SUSPENDED' ? 'danger' : 'primary'}
        loading={submitting}
        onConfirm={handleStatusConfirm}
        onCancel={() => setStatusTarget(null)}
      />
    </DashboardLayout>
  );
}
