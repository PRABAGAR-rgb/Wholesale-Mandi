import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  Mail,
  RefreshCw,
  ScrollText,
  Send,
  Server,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { SUPER_ADMIN_NAV } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import { emailService } from '../../services/emailService';
import { ROUTES } from '../../constants/routes';

const SAFE_TEST_TEMPLATES = [
  { value: 'WELCOME', label: 'Welcome Email' },
  { value: 'LOGIN_ALERT', label: 'Login Security Alert' },
  { value: 'PASSWORD_CHANGED', label: 'Password Changed Notice' },
  { value: 'SUPPLIER_APPROVED', label: 'Supplier Approved Notice' },
  { value: 'DELIVERY_PARTNER_APPROVED', label: 'Delivery Partner Approved Notice' },
];

export default function EmailDashboard() {
  const [statusInfo, setStatusInfo] = useState(null);
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [recipientEmail, setRecipientEmail] = useState('');
  const [templateType, setTemplateType] = useState('WELCOME');
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [sendingTest, setSendingTest] = useState(false);
  const [testingConn, setTestingConn] = useState(false);
  const [testResult, setTestResult] = useState(null);
  const [testError, setTestError] = useState('');

  const loadData = useCallback(async (signal) => {
    setLoading(true);
    setError('');
    try {
      const [statusRes, statsRes] = await Promise.all([
        emailService.getEmailStatus(signal),
        emailService.getEmailStatistics(signal),
      ]);
      setStatusInfo(statusRes?.data || null);
      setStats(statsRes?.data || null);
    } catch (err) {
      if (!err?.isCanceled) {
        setError(err?.message || 'Unable to load email service dashboard.');
      }
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    loadData(controller.signal);
    return () => controller.abort();
  }, [loadData]);

  const handleOpenConfirm = (e) => {
    e.preventDefault();
    setTestError('');
    setTestResult(null);
    if (!recipientEmail.trim() || !recipientEmail.includes('@')) {
      setTestError('Enter a valid authorized test recipient email address.');
      return;
    }
    setConfirmOpen(true);
  };

  const handleSendConfirmedTest = async () => {
    setConfirmOpen(false);
    setSendingTest(true);
    setTestError('');
    setTestResult(null);
    try {
      const res = await emailService.sendTestEmail({
        recipientEmail: recipientEmail.trim(),
        templateType,
        confirmed: true,
      });
      setTestResult(res?.data || { dispatched: false, message: res?.message });
      await loadData();
    } catch (err) {
      setTestError(err?.message || 'Test email request failed.');
    } finally {
      setSendingTest(false);
    }
  };

  const handleTestConnection = async () => {
    setTestingConn(true);
    setError('');
    try {
      const res = await emailService.testSmtpConnection();
      if (res?.data) {
        setStatusInfo(res.data);
      }
    } catch (err) {
      setError(err?.message || 'Unable to execute SMTP connection test.');
    } finally {
      setTestingConn(false);
    }
  };

  const chartData = Object.entries(stats?.byType || {}).map(([type, count]) => ({
    type: type.replace(/_/g, ' '),
    count,
  }));

  return (
    <DashboardLayout
      title="Email Service Dashboard"
      roleLabel="Super Admin"
      breadcrumbs={[{ label: 'Super Admin', to: ROUTES.SUPER_ADMIN_DASHBOARD }, { label: 'Email Service' }]}
      navItems={SUPER_ADMIN_NAV}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="text-sm text-muted">
              Real database-backed transactional outbox metrics and SMTP health status.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <button
              type="button"
              onClick={() => loadData()}
              className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-xs font-semibold text-dark hover:border-primary cursor-pointer"
            >
              <RefreshCw className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
              Refresh
            </button>
            <Link
              to={ROUTES.SUPER_ADMIN_EMAIL_LOGS}
              className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
            >
              <ScrollText className="h-3.5 w-3.5" aria-hidden="true" />
              View Email Logs
            </Link>
          </div>
        </div>

        {error && <ErrorMessage message={error} onRetry={() => loadData()} />}

        {loading ? (
          <LoadingSpinner label="Loading email service metrics..." />
        ) : (
          <>
            {statusInfo && (
              <div
                className={`rounded-2xl border p-5 ${
                  statusInfo.mailEnabled
                    ? 'border-emerald-200 bg-mint-bg/70'
                    : 'border-amber-200 bg-amber-50/70'
                }`}
              >
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="flex items-start gap-3">
                    <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-white text-primary shadow-xs">
                      <Server className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="font-display text-base font-bold text-dark">
                          SMTP Configuration &amp; Scheduler Diagnostics
                        </h2>
                        <span
                          className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                            statusInfo.mailEnabled
                              ? 'bg-primary text-white'
                              : 'bg-amber-600 text-white'
                          }`}
                        >
                          {statusInfo.mailEnabled ? 'SMTP ENABLED' : 'DEV SAFE MODE (DISABLED)'}
                        </span>
                        {statusInfo.smtpConnectionStatus && (
                          <span
                            className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                              statusInfo.smtpConnectionStatus === 'CONNECTED'
                                ? 'bg-emerald-100 text-primary'
                                : 'bg-white text-dark ring-1 ring-gray-200'
                            }`}
                          >
                            {statusInfo.smtpConnectionStatus}
                          </span>
                        )}
                      </div>
                      <p className="mt-1 text-xs text-muted">{statusInfo.statusMessage}</p>
                      <p className="mt-2 text-xs text-dark">
                        Primary Sender: <strong>{statusInfo.senderName}</strong> ({statusInfo.senderAddressMasked})
                        {' · '}Business Alert Email: <strong>{statusInfo.businessNotificationEmailMasked || statusInfo.senderAddressMasked}</strong>
                        {' · '}Host: <strong>{statusInfo.smtpHost}</strong>:{statusInfo.smtpPort} · Credentials:{' '}
                        <strong>{statusInfo.smtpCredentialsConfigured ? 'Present' : 'Missing'}</strong> · STARTTLS:{' '}
                        <strong>{statusInfo.startTlsRequired ? 'Required' : 'Optional'}</strong>
                      </p>
                      <p className="mt-1 text-xs text-muted">
                        Scheduler: <strong>{statusInfo.schedulerEnabled ? `Active (${statusInfo.schedulerIntervalSeconds ?? 10}s)` : 'Inactive'}</strong>
                        {' · '}Last SMTP Acceptance:{' '}
                        <strong>{statusInfo.lastSuccessfulSentAt ? new Date(statusInfo.lastSuccessfulSentAt).toLocaleString() : 'None yet'}</strong>
                      </p>
                      {statusInfo.smtpConnectionMessage && (
                        <p className="mt-1 text-xs text-dark">{statusInfo.smtpConnectionMessage}</p>
                      )}
                      {statusInfo.lastFailureSummary && (
                        <p className="mt-1 text-xs text-danger">
                          Last failure ({statusInfo.lastFailureErrorCode || 'ERROR'}): {statusInfo.lastFailureSummary}
                        </p>
                      )}
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={handleTestConnection}
                    disabled={testingConn}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-white px-3.5 py-2 text-xs font-semibold text-primary hover:bg-mint-bg disabled:opacity-50 cursor-pointer"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${testingConn ? 'animate-spin' : ''}`} aria-hidden="true" />
                    {testingConn ? 'Testing SMTP...' : 'Test SMTP Connection'}
                  </button>
                </div>
              </div>
            )}

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-5">
              <StatCard label="Total Email Jobs" value={stats?.totalEmails ?? 0} icon={Mail} />
              <StatCard label="SMTP Accepted" value={stats?.sentCount ?? 0} icon={CheckCircle2} tone="success" />
              <StatCard label="Pending / Retrying" value={stats?.pendingCount ?? 0} icon={Clock} tone="amber" />
              <StatCard label="Failed Jobs" value={stats?.failedCount ?? 0} icon={XCircle} tone="danger" />
              <StatCard
                label="SMTP Acceptance Rate"
                value={`${stats?.smtpAcceptanceRatePercent ?? 0}%`}
                icon={ShieldCheck}
                tone="success"
              />
            </div>

            {stats?.note && (
              <p className="text-xs text-muted">
                Note: {stats.note} Expired OTP jobs: <strong>{stats?.expiredCount ?? 0}</strong>.
              </p>
            )}

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
              <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm lg:col-span-7">
                <h2 className="font-display text-base font-bold text-dark">Email Volume by Template Type</h2>
                {chartData.length === 0 ? (
                  <p className="mt-6 text-sm text-muted">No email log activity recorded yet.</p>
                ) : (
                  <div className="mt-4 h-64 w-full">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={chartData} margin={{ top: 8, right: 16, left: -12, bottom: 24 }}>
                        <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                        <XAxis dataKey="type" tick={{ fontSize: 10 }} angle={-15} textAnchor="end" height={50} />
                        <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                        <Tooltip />
                        <Bar dataKey="count" fill="#166534" radius={[6, 6, 0, 0]} />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                )}
              </div>

              <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm lg:col-span-5">
                <h2 className="font-display text-base font-bold text-dark">Send Authorized Test Email</h2>
                <p className="mt-1 text-xs text-muted">
                  Restricted to configured test recipients (or your Super Admin email when allowlist is empty). Custom HTML and attachments are disabled.
                </p>

                <form onSubmit={handleOpenConfirm} noValidate className="mt-4 space-y-3.5">
                  {testError && <ErrorMessage message={testError} />}
                  {testResult && (
                    <div
                      className={`rounded-xl border p-3 text-xs ${
                        testResult.dispatched
                          ? 'border-emerald-200 bg-mint-bg text-primary'
                          : 'border-amber-200 bg-amber-50 text-amber-900'
                      }`}
                    >
                      <div className="flex items-start gap-2">
                        {testResult.dispatched ? (
                          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-secondary" aria-hidden="true" />
                        ) : (
                          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" aria-hidden="true" />
                        )}
                        <p>{testResult.message}</p>
                      </div>
                    </div>
                  )}

                  <div>
                    <label htmlFor="test-email-recipient" className="block text-xs font-semibold text-dark">
                      Recipient Email
                    </label>
                    <input
                      id="test-email-recipient"
                      type="email"
                      value={recipientEmail}
                      onChange={(e) => setRecipientEmail(e.target.value)}
                      placeholder="authorized.tester@domain.com"
                      className="mt-1 w-full rounded-xl border border-gray-200 px-3.5 py-2 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                    />
                  </div>

                  <div>
                    <label htmlFor="test-email-template" className="block text-xs font-semibold text-dark">
                      Template Selection
                    </label>
                    <select
                      id="test-email-template"
                      value={templateType}
                      onChange={(e) => setTemplateType(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                    >
                      {SAFE_TEST_TEMPLATES.map((t) => (
                        <option key={t.value} value={t.value}>
                          {t.label}
                        </option>
                      ))}
                    </select>
                  </div>

                  <button
                    type="submit"
                    disabled={sendingTest}
                    className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
                  >
                    <Send className="h-4 w-4" aria-hidden="true" />
                    {sendingTest ? 'Dispatching...' : 'Send Test Email'}
                  </button>
                </form>
              </div>
            </div>
          </>
        )}
      </div>

      <ConfirmDialog
        open={confirmOpen}
        title="Confirm Test Email Dispatch"
        description={`Send a ${templateType} test email to ${recipientEmail}?`}
        confirmLabel="Yes, Send Test Email"
        onConfirm={handleSendConfirmedTest}
        onCancel={() => setConfirmOpen(false)}
      />
    </DashboardLayout>
  );
}
