import { useEffect, useState } from 'react';
import { Activity, Database, Lock, RefreshCw, ShieldCheck, Wrench } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import StatCard from '../../components/dashboard/StatCard';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { systemService } from '../../services/systemService';

export default function SystemHealthDashboard() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [overview, setOverview] = useState(null);
  const [mfaStatus, setMfaStatus] = useState(null);
  const [mfaEnroll, setMfaEnroll] = useState(null);
  const [mfaCode, setMfaCode] = useState('');
  const [recoveryCodes, setRecoveryCodes] = useState([]);
  const [privacyRequests, setPrivacyRequests] = useState([]);

  const [maintEnabled, setMaintEnabled] = useState(false);
  const [maintMsg, setMaintMsg] = useState('');
  const [maintEnd, setMaintEnd] = useState('');

  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState('');
  const [error, setError] = useState('');

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const [sys, mfa, reqs] = await Promise.all([
        systemService.getSystemOverview(),
        systemService.getMfaStatus(),
        systemService.getAdminPrivacyRequests(),
      ]);
      setOverview(sys);
      setMaintEnabled(Boolean(sys.maintenanceMode));
      setMaintMsg(sys.maintenanceMessage || '');
      setMaintEnd(sys.maintenanceEstimatedEnd || '');
      setMfaStatus(mfa);
      setPrivacyRequests(reqs || []);
    } catch (err) {
      setError(err?.message || 'Unable to load system health console.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleMaintenanceSave = async (e) => {
    e.preventDefault();
    setFeedback('');
    try {
      await systemService.toggleMaintenance({ enabled: maintEnabled, message: maintMsg, estimatedEnd: maintEnd });
      setFeedback('Maintenance mode state saved.');
      await loadAll();
    } catch (err) {
      setError(err?.message || 'Failed to update maintenance mode.');
    }
  };

  const handleStartMfa = async () => {
    try {
      setMfaEnroll(await systemService.enrollMfa());
    } catch (err) {
      setError(err?.message || 'Unable to initiate TOTP MFA enrollment.');
    }
  };

  const handleConfirmMfa = async () => {
    try {
      const res = await systemService.confirmMfa(mfaCode);
      setRecoveryCodes(res.recoveryCodes || []);
      setMfaEnroll(null);
      setMfaCode('');
      setFeedback('TOTP MFA enabled successfully. Save recovery codes securely.');
      await loadAll();
    } catch (err) {
      setError(err?.message || 'Invalid MFA verification code.');
    }
  };

  const handleDisableMfa = async () => {
    try {
      await systemService.disableMfa(mfaCode);
      setMfaCode('');
      setFeedback('TOTP MFA disabled cleanly.');
      await loadAll();
    } catch (err) {
      setError(err?.message || 'Unable to disable MFA.');
    }
  };

  return (
    <DashboardLayout
      title="System Health, Maintenance Mode & MFA Security"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'System' }, { label: 'System Health' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex justify-end">
          <Button size="sm" variant="outline" onClick={loadAll}>
            <RefreshCw className="h-4 w-4" /> Refresh Telemetry
          </Button>
        </div>

        {error && <ErrorMessage message={error} onRetry={loadAll} />}
        {feedback && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-900">{feedback}</div>}

        {loading ? (
          <LoadingSpinner label="Collecting live JVM, Hikari pool & session metrics..." />
        ) : overview ? (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard title="Version / Profile" value={`v${overview.applicationVersion}`} subtitle={`Profile: ${overview.activeProfile} · Up: ${overview.uptimeSeconds}s`} icon={Activity} />
              <StatCard title="JVM Heap Usage" value={`${overview.jvmMemoryUsedMb} / ${overview.jvmMemoryMaxMb} MB`} subtitle={`CPUs: ${overview.availableProcessors} · Disk Free: ${overview.diskFreeGb} GB`} icon={Database} />
              <StatCard title="DB Pool & Sessions" value={`${overview.activeAuthSessions} Active Tabs`} subtitle={`DB Pool Active: ${overview.hikariPool?.activeConnections ?? 0} / ${overview.hikariPool?.totalConnections ?? '-'}`} icon={ShieldCheck} />
              <StatCard title="Email Queue & Webhooks" value={`${overview.pendingOrFailedEmails} Pending Emails`} subtitle={`Webhooks Recorded: ${overview.totalWebhookEventsRecorded}`} icon={Lock} />
            </div>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <form onSubmit={handleMaintenanceSave} className="rounded-2xl border border-emerald-100 bg-white p-5 shadow-sm space-y-4">
                <h3 className="flex items-center gap-2 font-display text-base font-bold text-dark">
                  <Wrench className="h-4 w-4 text-emerald-700" /> Maintenance Mode Control
                </h3>
                <label className="flex items-center gap-2 text-sm font-medium">
                  <input type="checkbox" checked={maintEnabled} onChange={(e) => setMaintEnabled(e.target.checked)} />
                  Enable Storefront & Checkout Maintenance Mode (HTTP 503)
                </label>
                <input
                  type="text"
                  value={maintMsg}
                  onChange={(e) => setMaintMsg(e.target.value)}
                  placeholder="Maintenance message shown to buyers"
                  className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
                <input
                  type="text"
                  value={maintEnd}
                  onChange={(e) => setMaintEnd(e.target.value)}
                  placeholder="Estimated completion window (optional)"
                  className="w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
                <Button type="submit" variant="primary" size="sm">Update Maintenance State</Button>
              </form>

              <div className="rounded-2xl border border-emerald-100 bg-white p-5 shadow-sm space-y-4">
                <h3 className="flex items-center gap-2 font-display text-base font-bold text-dark">
                  <Lock className="h-4 w-4 text-emerald-700" /> Optional TOTP MFA (Privileged Accounts)
                </h3>
                <p className="text-sm text-gray-600">
                  Status: <strong>{mfaStatus?.mfaEnabled ? 'ENABLED' : 'DISABLED (Opt-In)'}</strong> · Remaining Recovery Codes: {mfaStatus?.remainingRecoveryCodes ?? 0}
                </p>

                {!mfaStatus?.mfaEnabled && !mfaEnroll && (
                  <Button size="sm" variant="primary" onClick={handleStartMfa}>Start Authenticator Setup</Button>
                )}

                {mfaEnroll && (
                  <div className="space-y-2 rounded-xl bg-emerald-50 p-3 text-xs">
                    <p><strong>Secret Key:</strong> <span className="font-mono">{mfaEnroll.secret}</span></p>
                    <p className="break-all"><strong>OTPAuth URI:</strong> {mfaEnroll.otpAuthUri}</p>
                    <div className="flex gap-2">
                      <input type="text" value={mfaCode} onChange={(e) => setMfaCode(e.target.value)} placeholder="6-digit code" className="rounded border px-2 py-1" />
                      <Button size="sm" variant="primary" onClick={handleConfirmMfa}>Verify & Enable</Button>
                    </div>
                  </div>
                )}

                {mfaStatus?.mfaEnabled && (
                  <div className="flex gap-2">
                    <input type="text" value={mfaCode} onChange={(e) => setMfaCode(e.target.value)} placeholder="TOTP or recovery code" className="rounded-xl border px-3 py-1.5 text-sm" />
                    <Button size="sm" variant="outline" onClick={handleDisableMfa}>Disable MFA</Button>
                  </div>
                )}

                {recoveryCodes.length > 0 && (
                  <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs">
                    <p className="font-bold text-amber-900">Save Recovery Codes Now:</p>
                    <p className="mt-1 font-mono">{recoveryCodes.join('  ')}</p>
                  </div>
                )}
              </div>
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <div className="border-b border-gray-100 px-5 py-3 font-bold text-dark">Privacy & Account Data Requests</div>
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Code</th>
                    <th className="px-4 py-3">User</th>
                    <th className="px-4 py-3">Type</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {privacyRequests.map((p) => (
                    <tr key={p.id}>
                      <td className="px-4 py-3 font-mono text-xs">{p.requestCode}</td>
                      <td className="px-4 py-3">{p.userEmail}</td>
                      <td className="px-4 py-3">{p.requestType}</td>
                      <td className="px-4 py-3 font-semibold">{p.requestStatus}</td>
                      <td className="px-4 py-3">
                        {p.requestStatus === 'PENDING' && (
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => systemService.processAdminPrivacyRequest(p.id, { status: 'COMPLETED', resolutionNotes: 'Processed preserving accounting ledger.' }).then(loadAll)}
                          >
                            Mark Completed
                          </Button>
                        )}
                      </td>
                    </tr>
                  ))}
                  {privacyRequests.length === 0 && (
                    <tr><td colSpan={5} className="px-4 py-5 text-center text-gray-500">No pending privacy requests.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
