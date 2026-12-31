import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, RefreshCw, RotateCcw, Search } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { SUPER_ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Pagination from '../../components/common/Pagination';
import { emailService } from '../../services/emailService';
import { ROUTES } from '../../constants/routes';

const STATUS_BADGE = {
  SENT: 'bg-emerald-50 text-primary',
  PENDING: 'bg-amber-50 text-amber-800',
  PROCESSING: 'bg-sky-50 text-sky-700',
  FAILED: 'bg-red-50 text-danger',
  EXPIRED: 'bg-gray-100 text-muted',
};

export default function EmailLogs() {
  const [logsPage, setLogsPage] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [statusFilter, setStatusFilter] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [search, setSearch] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [retryingId, setRetryingId] = useState(null);
  const [actionMsg, setActionMsg] = useState('');

  const loadLogs = useCallback(
    async (signal) => {
      setLoading(true);
      setError('');
      try {
        const res = await emailService.getEmailLogs(
          {
            status: statusFilter || undefined,
            emailType: typeFilter || undefined,
            search: search.trim() || undefined,
            fromDate: fromDate ? new Date(fromDate).toISOString() : undefined,
            toDate: toDate ? new Date(`${toDate}T23:59:59Z`).toISOString() : undefined,
            page,
            size: 15,
          },
          signal
        );
        setLogsPage(res?.data || { content: [], page: 0, totalPages: 0, totalElements: 0 });
      } catch (err) {
        if (!err?.isCanceled) {
          setError(err?.message || 'Unable to load email logs.');
        }
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [statusFilter, typeFilter, search, fromDate, toDate, page]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadLogs(controller.signal);
    return () => controller.abort();
  }, [loadLogs]);

  const handleRetry = async (logId) => {
    setError('');
    setActionMsg('');
    setRetryingId(logId);
    try {
      const res = await emailService.retryEmailLog(logId);
      setActionMsg(`Email log #${logId} retry finished with status: ${res?.data?.status}`);
      await loadLogs();
    } catch (err) {
      setError(err?.message || 'Unable to retry email job.');
    } finally {
      setRetryingId(null);
    }
  };

  return (
    <DashboardLayout
      title="Email Delivery Logs"
      roleLabel="Super Admin"
      breadcrumbs={[
        { label: 'Super Admin', to: ROUTES.SUPER_ADMIN_DASHBOARD },
        { label: 'Email Service', to: ROUTES.SUPER_ADMIN_EMAIL_SERVICE },
        { label: 'Logs' },
      ]}
      navItems={SUPER_ADMIN_NAV}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            to={ROUTES.SUPER_ADMIN_EMAIL_SERVICE}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Back to Email Dashboard
          </Link>
          <button
            type="button"
            onClick={() => loadLogs()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-xs font-semibold text-dark hover:border-primary cursor-pointer"
          >
            <RefreshCw className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
            Refresh
          </button>
        </div>

        <div className="grid grid-cols-1 gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-5">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" aria-hidden="true" />
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setPage(0);
                setSearch(e.target.value);
              }}
              placeholder="Search subject or recipient..."
              aria-label="Search email logs"
              className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-xs focus:border-primary focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setPage(0);
              setStatusFilter(e.target.value);
            }}
            aria-label="Filter by delivery status"
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs focus:border-primary focus:outline-none"
          >
            <option value="">All Statuses</option>
            <option value="SENT">SENT</option>
            <option value="PENDING">PENDING</option>
            <option value="FAILED">FAILED</option>
            <option value="EXPIRED">EXPIRED</option>
          </select>
          <select
            value={typeFilter}
            onChange={(e) => {
              setPage(0);
              setTypeFilter(e.target.value);
            }}
            aria-label="Filter by email type"
            className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs focus:border-primary focus:outline-none"
          >
            <option value="">All Email Types</option>
            <option value="EMAIL_VERIFICATION">EMAIL_VERIFICATION</option>
            <option value="WELCOME">WELCOME</option>
            <option value="PASSWORD_RESET">PASSWORD_RESET</option>
            <option value="PASSWORD_CHANGED">PASSWORD_CHANGED</option>
            <option value="LOGIN_ALERT">LOGIN_ALERT</option>
            <option value="SUPPLIER_REGISTRATION">SUPPLIER_REGISTRATION</option>
            <option value="SUPPLIER_APPROVED">SUPPLIER_APPROVED</option>
            <option value="SUPPLIER_REJECTED">SUPPLIER_REJECTED</option>
            <option value="DELIVERY_PARTNER_APPROVED">DELIVERY_PARTNER_APPROVED</option>
            <option value="ADMIN_INVITATION">ADMIN_INVITATION</option>
            <option value="ACCOUNT_SUSPENDED">ACCOUNT_SUSPENDED</option>
            <option value="TEST_EMAIL">TEST_EMAIL</option>
          </select>
          <input
            type="date"
            value={fromDate}
            onChange={(e) => {
              setPage(0);
              setFromDate(e.target.value);
            }}
            aria-label="From date"
            className="rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
          />
          <input
            type="date"
            value={toDate}
            onChange={(e) => {
              setPage(0);
              setToDate(e.target.value);
            }}
            aria-label="To date"
            className="rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
          />
        </div>

        {error && <ErrorMessage message={error} onRetry={() => loadLogs()} />}
        {actionMsg && (
          <p className="rounded-xl border border-emerald-200 bg-mint-bg px-4 py-2.5 text-xs font-semibold text-primary">
            {actionMsg}
          </p>
        )}

        <div className="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
          {loading ? (
            <div className="p-8">
              <LoadingSpinner label="Loading email delivery logs..." />
            </div>
          ) : logsPage.content?.length === 0 ? (
            <p className="p-8 text-center text-sm text-muted">No matching email delivery logs found.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-100 text-left text-xs">
                <thead className="bg-surface text-[11px] font-bold uppercase tracking-wider text-muted">
                  <tr>
                    <th className="px-4 py-3">Recipient</th>
                    <th className="px-4 py-3">Type</th>
                    <th className="px-4 py-3">Subject</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Attempts</th>
                    <th className="px-4 py-3">Created</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {logsPage.content.map((row) => (
                    <tr key={row.id} className="hover:bg-surface/60">
                      <td className="px-4 py-3 font-medium text-dark">{row.recipientReference}</td>
                      <td className="px-4 py-3 text-muted">{row.emailType}</td>
                      <td className="px-4 py-3">
                        <p className="font-medium text-dark">{row.subject}</p>
                        {row.errorSummary && (
                          <p className="mt-0.5 text-[11px] text-danger">
                            {row.errorCode ? `${row.errorCode}: ` : ''}
                            {row.errorSummary}
                          </p>
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                            STATUS_BADGE[row.status] || 'bg-gray-100 text-muted'
                          }`}
                        >
                          {row.status}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-muted">{row.attemptCount}</td>
                      <td className="px-4 py-3 text-muted">
                        {new Date(row.createdAt).toLocaleString()}
                      </td>
                      <td className="px-4 py-3 text-right">
                        {row.retryable ? (
                          <button
                            type="button"
                            disabled={retryingId === row.id}
                            onClick={() => handleRetry(row.id)}
                            className="inline-flex items-center gap-1 rounded-lg bg-mint-bg px-2.5 py-1 text-[11px] font-semibold text-primary hover:bg-emerald-100 disabled:opacity-50 cursor-pointer"
                          >
                            <RotateCcw className="h-3 w-3" aria-hidden="true" />
                            {retryingId === row.id ? 'Retrying...' : 'Retry'}
                          </button>
                        ) : (
                          <span className="text-[11px] text-muted">—</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {logsPage.totalPages > 1 && (
          <Pagination
            currentPage={logsPage.page || 0}
            totalPages={logsPage.totalPages || 0}
            onPageChange={setPage}
          />
        )}
      </div>
    </DashboardLayout>
  );
}
