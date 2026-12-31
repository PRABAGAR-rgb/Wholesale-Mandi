import { useCallback, useEffect, useState } from 'react';
import { ScrollText } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { SUPER_ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import { adminService } from '../../services/adminService';

const EVENT_TYPES = [
  'REGISTRATION_CUSTOMER',
  'REGISTRATION_SUPPLIER',
  'REGISTRATION_DELIVERY_PARTNER',
  'SUPER_ADMIN_INITIALIZED',
  'ADMIN_INVITED',
  'ADMIN_ACTIVATED',
  'EMAIL_VERIFIED',
  'LOGIN_SUCCESS',
  'LOGIN_FAILURE',
  'LOGOUT',
  'TOKEN_REFRESHED',
  'REFRESH_TOKEN_REUSE_DETECTED',
  'PASSWORD_CHANGE',
  'PASSWORD_RESET_COMPLETED',
  'ACCOUNT_SUSPENDED',
  'ACCOUNT_REACTIVATED',
  'SUPPLIER_APPROVED',
  'SUPPLIER_REJECTED',
  'DELIVERY_PARTNER_APPROVED',
  'DELIVERY_PARTNER_REJECTED',
];

export default function SecurityAuditLogs() {
  const [logs, setLogs] = useState([]);
  const [eventType, setEventType] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await adminService.getAuditLogs({
        eventType: eventType || undefined,
        page,
        size: 20,
      });
      setLogs(res?.data?.content || []);
      setTotalPages(res?.data?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load security audit logs.');
    } finally {
      setLoading(false);
    }
  }, [eventType, page]);

  useEffect(() => {
    loadLogs();
  }, [loadLogs]);

  return (
    <DashboardLayout
      title="Security Audit Logs"
      roleLabel="Super Admin"
      breadcrumbs={[{ label: 'Super Admin' }, { label: 'Audit Logs' }]}
      navItems={SUPER_ADMIN_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <span className="text-xs font-semibold text-muted">Filter by Event Type</span>
          <select
            value={eventType}
            onChange={(e) => {
              setPage(0);
              setEventType(e.target.value);
            }}
            aria-label="Filter audit logs by event type"
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs font-medium focus:border-primary focus:outline-none"
          >
            <option value="">All Security Events</option>
            {EVENT_TYPES.map((type) => (
              <option key={type} value={type}>
                {type}
              </option>
            ))}
          </select>
        </div>

        {error && <ErrorMessage message={error} onRetry={loadLogs} />}

        {loading ? (
          <LoadingSpinner label="Loading audit logs..." />
        ) : logs.length === 0 ? (
          <EmptyState
            icon={ScrollText}
            title="No audit events found"
            description="No security audit records match the selected filter."
          />
        ) : (
          <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs sm:text-sm">
                <thead className="bg-mint-bg text-xs uppercase text-primary">
                  <tr>
                    <th className="px-4 py-3 font-semibold">Timestamp (Local)</th>
                    <th className="px-4 py-3 font-semibold">Event</th>
                    <th className="px-4 py-3 font-semibold">Status</th>
                    <th className="px-4 py-3 font-semibold">User</th>
                    <th className="px-4 py-3 font-semibold">IP</th>
                    <th className="px-4 py-3 font-semibold">Description</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {logs.map((log) => (
                    <tr key={log.id} className="hover:bg-mint-bg/20">
                      <td className="whitespace-nowrap px-4 py-3 text-xs text-muted">
                        {new Date(log.createdAt).toLocaleString()}
                      </td>
                      <td className="px-4 py-3 font-semibold text-dark">{log.eventType}</td>
                      <td className="px-4 py-3">
                        <span
                          className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                            log.eventStatus === 'SUCCESS'
                              ? 'bg-emerald-50 text-emerald-700'
                              : log.eventStatus === 'BLOCKED'
                              ? 'bg-amber-50 text-amber-800'
                              : 'bg-red-50 text-danger'
                          }`}
                        >
                          {log.eventStatus}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-xs text-dark">{log.userEmail || '—'}</td>
                      <td className="px-4 py-3 text-xs text-muted">{log.ipAddress || '—'}</td>
                      <td className="max-w-xs truncate px-4 py-3 text-xs text-muted">
                        {log.description}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {totalPages > 1 && (
              <div className="flex items-center justify-between border-t border-gray-100 px-4 py-3 text-xs">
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
    </DashboardLayout>
  );
}
