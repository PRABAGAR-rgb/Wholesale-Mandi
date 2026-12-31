import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  FileWarning,
  Search,
  Settings,
  ShieldCheck,
  Truck,
  XCircle,
} from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import Pagination from '../../components/common/Pagination';
import Button from '../../components/common/Button';
import ProfileAvatar from '../../components/profile/ProfileAvatar';
import DocumentStatusBadge from '../../components/profile/DocumentStatusBadge';
import { kycService } from '../../services/kycService';
import { useAuth } from '../../hooks/useAuth';
import { PERMISSIONS } from '../../constants/permissions';
import { ROUTES } from '../../constants/routes';

const FILTERS = [
  { key: 'ALL', label: 'All' },
  { key: 'PENDING', label: 'Pending' },
  { key: 'VERIFIED', label: 'Verified' },
  { key: 'REJECTED', label: 'Rejected' },
  { key: 'INCOMPLETE', label: 'Incomplete' },
  { key: 'EXPIRING_SOON', label: 'Expiring Soon' },
  { key: 'EXPIRED', label: 'Expired' },
];

export default function DeliveryPartnerKycManagement() {
  const { roles, permissions, hasPermission } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [stats, setStats] = useState(null);
  const [rows, setRows] = useState([]);
  const [expiringDocs, setExpiringDocs] = useState([]);
  const [policy, setPolicy] = useState(null);
  const [auditLogs, setAuditLogs] = useState([]);

  const [filter, setFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [showPolicyPanel, setShowPolicyPanel] = useState(false);
  const [showAuditPanel, setShowAuditPanel] = useState(false);
  const [savingPolicy, setSavingPolicy] = useState(false);

  const canManagePolicy = hasPermission(PERMISSIONS.MANAGE_KYC_POLICIES);
  const canViewAudit = hasPermission(PERMISSIONS.VIEW_KYC_AUDIT_LOGS);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [statsRes, listRes, expRes] = await Promise.all([
        kycService.getDashboardStats(),
        kycService.listPartnerKyc({ filter, search: search.trim(), page, size: 15 }),
        kycService.listExpiringDocuments(30).catch(() => []),
      ]);
      setStats(statsRes);
      setRows(listRes?.content || []);
      setTotalPages(listRes?.totalPages || 0);
      setExpiringDocs(expRes || []);
    } catch (err) {
      setError(err?.message || 'Unable to load delivery partner KYC queue.');
    } finally {
      setLoading(false);
    }
  }, [filter, search, page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleOpenPolicy = async () => {
    setShowPolicyPanel((p) => !p);
    setShowAuditPanel(false);
    if (!policy) {
      try {
        const res = await kycService.getPolicy();
        setPolicy(res);
      } catch (err) {
        setError(err?.message || 'Unable to load KYC policy.');
      }
    }
  };

  const handleOpenAuditLogs = async () => {
    setShowAuditPanel((p) => !p);
    setShowPolicyPanel(false);
    try {
      const logs = await kycService.getAuditLogs(0, 30);
      setAuditLogs(logs);
    } catch (err) {
      setError(err?.message || 'Unable to load KYC audit logs.');
    }
  };

  const handleSavePolicy = async (e) => {
    e.preventDefault();
    if (!policy) return;
    setSavingPolicy(true);
    setFeedback('');
    setError('');
    try {
      const updated = await kycService.updatePolicy(policy);
      setPolicy(updated);
      setFeedback('KYC policy rules and retention settings updated cleanly.');
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to save KYC policy.');
    } finally {
      setSavingPolicy(false);
    }
  };

  const handleRunExpirySweep = async () => {
    setFeedback('');
    setError('');
    try {
      const res = await kycService.runExpiryCheckNow();
      setFeedback(`Expiry check completed: ${res?.processedCount || 0} alerts/transitions, ${res?.purgedCount || 0} retention-expired files purged.`);
      await loadData();
    } catch (err) {
      setError(err?.message || 'Unable to execute expiry check.');
    }
  };

  const statCards = [
    { label: 'Total Delivery Partners', value: stats?.totalDeliveryPartners ?? 0, icon: Truck, tone: 'text-dark' },
    { label: 'Verified Partners', value: stats?.verifiedPartners ?? 0, icon: CheckCircle2, tone: 'text-primary' },
    { label: 'Pending Verification', value: stats?.pendingVerification ?? 0, icon: Clock, tone: 'text-amber-700' },
    { label: 'Incomplete KYC', value: stats?.incompleteKyc ?? 0, icon: FileWarning, tone: 'text-blue-700' },
    { label: 'Rejected / Action Req.', value: stats?.rejectedOrActionRequired ?? 0, icon: XCircle, tone: 'text-danger' },
    { label: 'Expiring Docs (<=30d)', value: stats?.expiringSoonDocuments ?? 0, icon: AlertTriangle, tone: 'text-amber-700' },
    { label: 'Expired Docs', value: stats?.expiredDocuments ?? 0, icon: XCircle, tone: 'text-danger' },
  ];

  return (
    <DashboardLayout
      title="Delivery Partner KYC Verification"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Delivery Partner KYC' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {/* Summary Cards */}
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 xl:grid-cols-7">
          {statCards.map((card) => {
            const Icon = card.icon;
            return (
              <div key={card.label} className="rounded-2xl border border-gray-100 bg-white p-4 shadow-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[11px] font-semibold text-muted">{card.label}</span>
                  <Icon className={`h-4 w-4 shrink-0 ${card.tone}`} aria-hidden="true" />
                </div>
                <p className={`mt-2 font-display text-xl font-bold ${card.tone}`}>{card.value}</p>
              </div>
            );
          })}
        </div>

        {/* Action & Filter Toolbar */}
        <div className="flex flex-col gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="relative min-w-[240px] flex-1 max-w-md">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted" />
              <input
                type="search"
                value={search}
                onChange={(e) => {
                  setPage(0);
                  setSearch(e.target.value);
                }}
                placeholder="Search by partner name, email, partner ID, or vehicle no..."
                aria-label="Search delivery partners"
                className="w-full rounded-xl border border-gray-200 py-2 pl-9 pr-3 text-xs focus:border-primary focus:outline-none"
              />
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button type="button" variant="outline" size="sm" onClick={handleRunExpirySweep}>
                Run Expiry Monitor
              </Button>
              {canManagePolicy && (
                <Button type="button" variant="outline" size="sm" onClick={handleOpenPolicy}>
                  <Settings className="h-4 w-4" aria-hidden="true" />
                  KYC Policy Settings
                </Button>
              )}
              {canViewAudit && (
                <Button type="button" variant="ghost" size="sm" onClick={handleOpenAuditLogs}>
                  <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                  KYC Audit Logs
                </Button>
              )}
            </div>
          </div>

          <div className="flex flex-wrap gap-1.5">
            {FILTERS.map((f) => (
              <button
                key={f.key}
                type="button"
                onClick={() => {
                  setPage(0);
                  setFilter(f.key);
                }}
                className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition cursor-pointer ${
                  filter === f.key
                    ? 'bg-primary text-white'
                    : 'border border-gray-200 bg-surface text-dark hover:bg-mint-bg'
                }`}
              >
                {f.label}
              </button>
            ))}
          </div>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-xs font-semibold text-primary">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadData} />}

        {/* Expiring Soon Strip */}
        {expiringDocs.length > 0 && (
          <div className="rounded-2xl border border-amber-200 bg-amber-50/70 p-4 text-xs">
            <p className="font-bold text-amber-900">
              Expiry Attention ({expiringDocs.length} document(s) expiring within 30 days or already expired)
            </p>
            <p className="mt-1 text-amber-800">
              Filter by <strong>Expiring Soon</strong> or <strong>Expired</strong> below to open each partner dossier and inspect renewal status.
            </p>
          </div>
        )}

        {/* Super Admin Policy Configuration Panel */}
        {showPolicyPanel && policy && canManagePolicy && (
          <form onSubmit={handleSavePolicy} className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-sm space-y-4">
            <h2 className="font-display text-base font-bold text-dark">Super Admin KYC &amp; Retention Policy</h2>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 text-xs">
              {[
                { key: 'requireAadhaarOrAltId', label: 'Require Masked Aadhaar or Alt Govt ID' },
                { key: 'requirePan', label: 'Require PAN Card (Tax / Payouts)' },
                { key: 'requireDrivingLicence', label: 'Require Valid Driving Licence' },
                { key: 'requireVehicleRc', label: 'Require Vehicle RC Document' },
                { key: 'requireVehicleInsurance', label: 'Require Vehicle Insurance' },
                { key: 'requireKycForNewPartnerAssignment', label: 'Require Verified KYC Before New Dispatch' },
              ].map((item) => (
                <label key={item.key} className="flex items-center gap-2 rounded-xl border border-gray-200 p-3 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(policy[item.key])}
                    onChange={(e) => setPolicy((p) => ({ ...p, [item.key]: e.target.checked }))}
                    className="accent-primary"
                  />
                  <span className="font-semibold text-dark">{item.label}</span>
                </label>
              ))}
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3 text-xs">
              <div>
                <label htmlFor="grace-days" className="block font-semibold text-dark">Existing Partner Grace Period (Days)</label>
                <input
                  id="grace-days"
                  type="number"
                  min={0}
                  value={policy.existingPartnerGracePeriodDays}
                  onChange={(e) => setPolicy((p) => ({ ...p, existingPartnerGracePeriodDays: Number(e.target.value) }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2"
                />
              </div>
              <div>
                <label htmlFor="superseded-days" className="block font-semibold text-dark">Superseded Doc Retention (Days)</label>
                <input
                  id="superseded-days"
                  type="number"
                  min={1}
                  value={policy.retentionDaysAfterSuperseded}
                  onChange={(e) => setPolicy((p) => ({ ...p, retentionDaysAfterSuperseded: Number(e.target.value) }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2"
                />
              </div>
              <div>
                <label htmlFor="rejected-days" className="block font-semibold text-dark">Rejected Doc Retention (Days)</label>
                <input
                  id="rejected-days"
                  type="number"
                  min={1}
                  value={policy.retentionDaysAfterRejection}
                  onChange={(e) => setPolicy((p) => ({ ...p, retentionDaysAfterRejection: Number(e.target.value) }))}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2"
                />
              </div>
            </div>

            <Button type="submit" size="sm" disabled={savingPolicy}>
              {savingPolicy ? 'Saving Policy...' : 'Save Policy Configuration'}
            </Button>
          </form>
        )}

        {/* Super Admin KYC Audit Logs Panel */}
        {showAuditPanel && canViewAudit && (
          <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-3">
            <h2 className="font-display text-base font-bold text-dark">Recent KYC &amp; Photo Access Audit Logs</h2>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-surface text-left font-semibold uppercase text-muted">
                  <tr>
                    <th className="px-3 py-2">Time</th>
                    <th className="px-3 py-2">Actor</th>
                    <th className="px-3 py-2">Action</th>
                    <th className="px-3 py-2">Resource</th>
                    <th className="px-3 py-2">Result</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {auditLogs.map((log) => (
                    <tr key={log.id}>
                      <td className="px-3 py-2 text-muted">{new Date(log.createdAt).toLocaleString()}</td>
                      <td className="px-3 py-2 font-semibold">{log.actorName} ({log.actorRole})</td>
                      <td className="px-3 py-2 font-mono">{log.actionType}</td>
                      <td className="px-3 py-2">{log.entityType} #{log.entityId}</td>
                      <td className="px-3 py-2 text-muted">{log.reason || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* Main Searchable KYC Roster Table (No Full Aadhaar / PAN Exposed) */}
        {loading ? (
          <LoadingSpinner label="Loading delivery partner KYC records..." />
        ) : rows.length === 0 ? (
          <EmptyState
            icon={Truck}
            title="No delivery partners match your filter"
            description="Adjust the status tab or search term to inspect other delivery partners."
          />
        ) : (
          <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-xs">
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-mint-bg text-left font-semibold uppercase text-primary">
                  <tr>
                    <th className="px-4 py-3">Partner</th>
                    <th className="px-4 py-3">Vehicle</th>
                    <th className="px-4 py-3">Overall KYC Status</th>
                    <th className="px-4 py-3 text-center">Submitted / Pending / Approved</th>
                    <th className="px-4 py-3">Submitted / Last Reviewed</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {rows.map((row) => (
                    <tr key={row.deliveryPartnerId} className="hover:bg-mint-bg/20">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-3">
                          <ProfileAvatar src={row.profileImageUrl} fullName={row.fullName} size="md" />
                          <div>
                            <p className="font-bold text-dark">
                              {row.fullName}{' '}
                              <span className="font-normal text-muted">#{row.deliveryPartnerId}</span>
                            </p>
                            <p className="text-[11px] text-muted">{row.email}</p>
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        <p className="font-semibold text-dark">{row.vehicleType?.replaceAll('_', ' ')}</p>
                        <p className="font-mono text-[11px] text-muted">{row.vehicleNumber}</p>
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-col gap-1 items-start">
                          <DocumentStatusBadge status={row.overallStatus} />
                          {(row.expiringSoonCount > 0 || row.expiredCount > 0) && (
                            <span className="text-[10px] font-semibold text-amber-700">
                              {row.expiredCount > 0
                                ? `${row.expiredCount} expired doc(s)`
                                : `${row.expiringSoonCount} expiring soon`}
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="px-4 py-3 text-center font-semibold text-dark">
                        {row.submittedDocumentCount} sub · {row.pendingDocumentCount} pend · {row.approvedDocumentCount} app
                      </td>
                      <td className="px-4 py-3 text-muted">
                        <p>Sub: {row.submittedAt ? new Date(row.submittedAt).toLocaleDateString() : '—'}</p>
                        <p>Rev: {row.lastReviewedAt ? new Date(row.lastReviewedAt).toLocaleDateString() : '—'}</p>
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/admin/delivery-partners/${row.deliveryPartnerId}/kyc`}
                          className="inline-flex items-center rounded-xl bg-primary px-3 py-1.5 font-semibold text-white transition hover:bg-primary-dark"
                        >
                          Review Documents
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {totalPages > 1 && (
          <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
        )}
      </div>
    </DashboardLayout>
  );
}
