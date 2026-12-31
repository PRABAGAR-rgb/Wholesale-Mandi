import { useCallback, useEffect, useState } from 'react';
import { Search, Users } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import { adminService } from '../../services/adminService';
import { useAuth } from '../../hooks/useAuth';
import { ROLES } from '../../constants/roles';
import ProfileAvatar from '../../components/profile/ProfileAvatar';

export default function ManageUsers() {
  const { roles } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles);

  const [users, setUsers] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [pendingAction, setPendingAction] = useState(null);
  const [actionReason, setActionReason] = useState('');
  const [updating, setUpdating] = useState(false);

  const fetchUsers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await adminService.getUsers({
        search: search.trim() || undefined,
        accountStatus: statusFilter || undefined,
        role: roleFilter || undefined,
        page,
        size: 12,
      });
      setUsers(res?.data?.content || []);
      setTotalPages(res?.data?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load users.');
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, roleFilter, page]);

  useEffect(() => {
    fetchUsers();
  }, [fetchUsers]);

  const confirmStatusChange = async () => {
    if (!pendingAction) return;
    setUpdating(true);
    try {
      await adminService.updateUserStatus(pendingAction.user.id, {
        accountStatus: pendingAction.nextStatus,
        reason: actionReason.trim() || undefined,
      });
      setPendingAction(null);
      setActionReason('');
      await fetchUsers();
    } catch (err) {
      setError(err?.message || 'Unable to update user status.');
      setPendingAction(null);
    } finally {
      setUpdating(false);
    }
  };

  return (
    <DashboardLayout
      title="Manage Users"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Users' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        {/* Filters */}
        <div className="grid grid-cols-1 gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm sm:grid-cols-4">
          <div className="relative sm:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setPage(0);
                setSearch(e.target.value);
              }}
              placeholder="Search by name or email..."
              aria-label="Search users"
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-sm focus:border-primary focus:outline-none"
            />
          </div>

          <select
            value={roleFilter}
            onChange={(e) => {
              setPage(0);
              setRoleFilter(e.target.value);
            }}
            aria-label="Filter by role"
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm focus:border-primary focus:outline-none"
          >
            <option value="">All Roles</option>
            {Object.values(ROLES).map((r) => (
              <option key={r} value={r}>
                {r}
              </option>
            ))}
          </select>

          <select
            value={statusFilter}
            onChange={(e) => {
              setPage(0);
              setStatusFilter(e.target.value);
            }}
            aria-label="Filter by account status"
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm focus:border-primary focus:outline-none"
          >
            <option value="">All Statuses</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="PENDING">PENDING</option>
            <option value="SUSPENDED">SUSPENDED</option>
            <option value="INACTIVE">INACTIVE</option>
            <option value="BLOCKED">BLOCKED</option>
          </select>
        </div>

        {error && <ErrorMessage message={error} onRetry={fetchUsers} />}

        {loading ? (
          <LoadingSpinner label="Loading users..." />
        ) : users.length === 0 ? (
          <EmptyState
            icon={Users}
            title="No users match your filters"
            description="Try adjusting the search text, role filter, or account status."
          />
        ) : (
          <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="bg-mint-bg text-xs uppercase text-primary">
                  <tr>
                    <th className="px-5 py-3.5 font-semibold">User</th>
                    <th className="px-5 py-3.5 font-semibold">Roles</th>
                    <th className="px-5 py-3.5 font-semibold">Status</th>
                    <th className="px-5 py-3.5 font-semibold">Email Verified</th>
                    <th className="px-5 py-3.5 font-semibold text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {users.map((u) => {
                    const isPrivileged =
                      u.roles.includes(ROLES.SUPER_ADMIN) || u.roles.includes(ROLES.ADMIN);
                    const canModify = roles.includes(ROLES.SUPER_ADMIN) || !isPrivileged;
                    return (
                      <tr key={u.id} className="hover:bg-mint-bg/20">
                        <td className="px-5 py-3.5">
                          <div className="flex items-center gap-3">
                            <ProfileAvatar src={u.profileImageUrl} fullName={u.fullName} size="sm" />
                            <div>
                              <p className="font-semibold text-dark">{u.fullName}</p>
                              <p className="text-xs text-muted">{u.email}</p>
                            </div>
                          </div>
                        </td>
                        <td className="px-5 py-3.5">
                          <div className="flex flex-wrap gap-1">
                            {u.roles.map((r) => (
                              <span
                                key={r}
                                className="rounded-full bg-mint-bg px-2.5 py-0.5 text-[11px] font-semibold text-primary"
                              >
                                {r}
                              </span>
                            ))}
                          </div>
                        </td>
                        <td className="px-5 py-3.5">
                          <span
                            className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                              u.accountStatus === 'ACTIVE'
                                ? 'bg-emerald-50 text-emerald-700'
                                : u.accountStatus === 'SUSPENDED' || u.accountStatus === 'BLOCKED'
                                ? 'bg-red-50 text-danger'
                                : 'bg-amber-50 text-amber-800'
                            }`}
                          >
                            {u.accountStatus}
                          </span>
                        </td>
                        <td className="px-5 py-3.5 text-xs text-dark">
                          {u.emailVerified ? 'Verified' : 'Unverified'}
                        </td>
                        <td className="px-5 py-3.5 text-right">
                          {canModify ? (
                            u.accountStatus === 'ACTIVE' ? (
                              <button
                                type="button"
                                onClick={() =>
                                  setPendingAction({ user: u, nextStatus: 'SUSPENDED' })
                                }
                                className="rounded-lg bg-red-50 px-3 py-1.5 text-xs font-semibold text-danger hover:bg-red-100 cursor-pointer"
                              >
                                Suspend
                              </button>
                            ) : (
                              <button
                                type="button"
                                onClick={() =>
                                  setPendingAction({ user: u, nextStatus: 'ACTIVE' })
                                }
                                className="rounded-lg bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-100 cursor-pointer"
                              >
                                Activate
                              </button>
                            )
                          ) : (
                            <span className="text-xs text-muted">Protected</span>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            {totalPages > 1 && (
              <div className="flex items-center justify-between border-t border-gray-100 px-5 py-3 text-xs">
                <span className="text-muted">
                  Page {page + 1} of {totalPages}
                </span>
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={page === 0}
                    onClick={() => setPage((p) => p - 1)}
                    className="rounded-lg border border-gray-200 px-3 py-1 font-semibold disabled:opacity-40 cursor-pointer"
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((p) => p + 1)}
                    className="rounded-lg border border-gray-200 px-3 py-1 font-semibold disabled:opacity-40 cursor-pointer"
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </div>

      <ConfirmDialog
        open={Boolean(pendingAction)}
        title={
          pendingAction?.nextStatus === 'SUSPENDED'
            ? 'Suspend Account'
            : 'Activate Account'
        }
        message={`Change account status for ${pendingAction?.user?.email} to ${pendingAction?.nextStatus}?`}
        confirmLabel={pendingAction?.nextStatus === 'SUSPENDED' ? 'Suspend' : 'Activate'}
        variant={pendingAction?.nextStatus === 'SUSPENDED' ? 'danger' : 'primary'}
        loading={updating}
        onConfirm={confirmStatusChange}
        onCancel={() => {
          setPendingAction(null);
          setActionReason('');
        }}
      >
        <label htmlFor="status-reason" className="block text-xs font-semibold text-dark">
          Reason (optional)
        </label>
        <input
          id="status-reason"
          type="text"
          value={actionReason}
          onChange={(e) => setActionReason(e.target.value)}
          placeholder="Audit log note"
          className="mt-1.5 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
        />
      </ConfirmDialog>
    </DashboardLayout>
  );
}
