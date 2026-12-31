import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, KeyRound, LogOut, Mail, Monitor, ShieldCheck, Trash2 } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import Button from '../../components/common/Button';
import { sessionService } from '../../services/sessionService';
import { useAuth } from '../../hooks/useAuth';
import { ROUTES } from '../../constants/routes';

export default function AccountSecurity() {
  const { roles, permissions, sessionId, logout, logoutAll } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);
  const navigate = useNavigate();

  const [sessions, setSessions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [confirmLogoutAllOpen, setConfirmLogoutAllOpen] = useState(false);
  const [actionBusy, setActionBusy] = useState(false);

  const loadSessions = useCallback(async (signal) => {
    setLoading(true);
    setError('');
    try {
      const res = await sessionService.getSessions(signal);
      setSessions(res.data || []);
    } catch (err) {
      if (!err?.isCanceled) {
        setError(err?.message || 'Unable to load active sessions.');
      }
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    loadSessions(controller.signal);
    return () => controller.abort();
  }, [loadSessions]);

  const handleRevokeSession = async (sessionIdentifier) => {
    setError('');
    try {
      await sessionService.revokeSession(sessionIdentifier);
      if (sessionIdentifier === sessionId) {
        await logout();
        navigate(ROUTES.LOGIN);
        return;
      }
      await loadSessions();
    } catch (err) {
      setError(err?.message || 'Unable to revoke session.');
    }
  };

  const handleLogoutCurrentTab = async () => {
    setActionBusy(true);
    try {
      await logout();
      navigate(ROUTES.LOGIN);
    } finally {
      setActionBusy(false);
    }
  };

  const handleLogoutAll = async () => {
    setActionBusy(true);
    try {
      await logoutAll();
      setConfirmLogoutAllOpen(false);
      navigate(ROUTES.LOGIN);
    } finally {
      setActionBusy(false);
    }
  };

  return (
    <DashboardLayout
      title="Account Security"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Profile', to: '/profile' }, { label: 'Security' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          <div>
            <h2 className="font-display text-lg font-bold text-dark">Password &amp; Tab Controls</h2>
            <p className="mt-1 text-sm text-muted">
              Changing your password signs out all active browser tabs and device sessions for your account.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <button
              type="button"
              onClick={handleLogoutCurrentTab}
              disabled={actionBusy}
              className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-4 py-2 text-xs font-semibold text-dark hover:border-primary cursor-pointer disabled:opacity-50"
            >
              <LogOut className="h-4 w-4 text-primary" aria-hidden="true" />
              Logout This Tab Only
            </button>
            <Button to={ROUTES.CHANGE_PASSWORD} variant="outline" size="sm">
              <KeyRound className="h-4 w-4" aria-hidden="true" />
              Change Password
            </Button>
            <Button to={ROUTES.ACCOUNT_NOTIFICATIONS} variant="outline" size="sm">
              <Mail className="h-4 w-4" aria-hidden="true" />
              Email Preferences
            </Button>
          </div>
        </div>

        <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="font-display text-lg font-bold text-dark">Active Sessions</h2>
              <p className="mt-1 text-sm text-muted">
                Each browser tab maintains its own server-side session. Revoking a session does not affect other accounts.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setConfirmLogoutAllOpen(true)}
              disabled={actionBusy}
              className="inline-flex items-center gap-1.5 rounded-xl bg-red-50 px-4 py-2 text-xs font-semibold text-danger hover:bg-red-100 cursor-pointer disabled:opacity-50"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              Logout All Sessions
            </button>
          </div>

          <div className="mt-5">
            {error && <ErrorMessage message={error} onRetry={() => loadSessions()} />}
            {loading ? (
              <LoadingSpinner label="Loading active sessions..." />
            ) : sessions.length === 0 ? (
              <p className="text-sm text-muted">No active sessions found for your account.</p>
            ) : (
              <div className="space-y-3">
                {sessions.map((s) => {
                  const isCurrent = Boolean(s.current || (sessionId && s.sessionIdentifier === sessionId));
                  return (
                    <div
                      key={s.sessionIdentifier || s.id}
                      className={`flex flex-wrap items-center justify-between gap-3 rounded-xl border p-4 ${
                        isCurrent
                          ? 'border-emerald-300 bg-mint-bg/70'
                          : 'border-gray-100 bg-surface'
                      }`}
                    >
                      <div className="flex items-start gap-3">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-white text-primary shadow-xs">
                          <Monitor className="h-5 w-5" aria-hidden="true" />
                        </span>
                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <p className="text-sm font-bold text-dark">
                              {s.browserLabel || 'Web Browser'} · {s.deviceSummary || 'Browser Session'}
                            </p>
                            {isCurrent && (
                              <span className="inline-flex items-center gap-1 rounded-full bg-primary px-2.5 py-0.5 text-[11px] font-semibold text-white">
                                <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                                Current Tab
                              </span>
                            )}
                            <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-primary">
                              <ShieldCheck className="h-3 w-3" aria-hidden="true" />
                              {s.status || 'ACTIVE'}
                            </span>
                          </div>
                          <p className="mt-1 text-xs text-muted">
                            Session ID: {(s.sessionIdentifier || '').slice(0, 8)}... · Started{' '}
                            {new Date(s.createdAt).toLocaleString()} · Last active{' '}
                            {new Date(s.lastActivityAt || s.createdAt).toLocaleString()} · Expires{' '}
                            {new Date(s.expiresAt).toLocaleDateString()}
                          </p>
                        </div>
                      </div>

                      <button
                        type="button"
                        onClick={() => handleRevokeSession(s.sessionIdentifier || String(s.id))}
                        className="inline-flex items-center gap-1 rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-danger ring-1 ring-red-200 hover:bg-red-50 cursor-pointer"
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                        {isCurrent ? 'Logout This Tab' : 'Revoke Session'}
                      </button>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </div>

      <ConfirmDialog
        open={confirmLogoutAllOpen}
        title="Logout from all devices and tabs?"
        description="This will immediately revoke every active session belonging to your account across all browser tabs and devices. Sessions belonging to other user accounts will not be affected."
        confirmLabel="Yes, Logout All Sessions"
        tone="danger"
        onConfirm={handleLogoutAll}
        onCancel={() => setConfirmLogoutAllOpen(false)}
      />
    </DashboardLayout>
  );
}
