import { useCallback, useEffect, useState } from 'react';
import { Save, Settings } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';

export default function BusinessSettings() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [form, setForm] = useState(null);
  const [auditLogs, setAuditLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const loadSettings = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [settingsRes, auditRes] = await Promise.all([
        erpService.getBusinessSettings(),
        erpService.getErpAuditLogs({ page: 0, size: 15 }).catch(() => ({ content: [] })),
      ]);
      setForm(settingsRes);
      setAuditLogs(auditRes?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load business settings.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSettings();
  }, [loadSettings]);

  const handleSave = async (e) => {
    e.preventDefault();
    if (!form) return;
    setSaving(true);
    setError('');
    setFeedback('');
    try {
      const updated = await erpService.updateBusinessSettings({
        businessName: form.businessName,
        businessAddress: form.businessAddress,
        businessPhone: form.businessPhone,
        supportEmail: form.supportEmail,
        currency: form.currency,
        timezone: form.timezone,
        operatingHours: form.operatingHours,
        weeklyHolidays: form.weeklyHolidays,
        purchaseApprovalRequired: form.purchaseApprovalRequired,
        expenseApprovalRequired: form.expenseApprovalRequired,
        separateExpenseApprover: form.separateExpenseApprover,
        wastageApprovalRequired: form.wastageApprovalRequired,
        quotationValidityDays: Number(form.quotationValidityDays),
        returnWindowHours: Number(form.returnWindowHours),
        creditReminderDaysBefore: Number(form.creditReminderDaysBefore),
        overdueReminderIntervalDays: Number(form.overdueReminderIntervalDays),
      });
      setForm(updated);
      setFeedback('Platform business configuration updated cleanly.');
    } catch (err) {
      setError(err?.message || 'Failed to update business settings.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <DashboardLayout
      title="Business ERP Configuration"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Settings' }, { label: 'Business Settings' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading platform settings..." />
      ) : error && !form ? (
        <ErrorMessage message={error} onRetry={loadSettings} />
      ) : form ? (
        <div className="space-y-6">
          {feedback && (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
              {feedback}
            </div>
          )}
          {error && <ErrorMessage message={error} />}

          <form onSubmit={handleSave} className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-5">
            <div className="flex items-center gap-2">
              <Settings className="h-5 w-5 text-primary" />
              <h2 className="font-display text-lg font-bold text-dark">Mandi Organization &amp; Governance Policies</h2>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="block text-xs font-semibold text-dark">Business Name</label>
                <input
                  type="text"
                  value={form.businessName || ''}
                  onChange={(e) => setForm({ ...form, businessName: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Currency</label>
                <input
                  type="text"
                  value={form.currency || 'INR'}
                  onChange={(e) => setForm({ ...form, currency: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Business Timezone</label>
                <input
                  type="text"
                  value={form.timezone || 'Asia/Kolkata'}
                  onChange={(e) => setForm({ ...form, timezone: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Support Email</label>
                <input
                  type="email"
                  value={form.supportEmail || ''}
                  onChange={(e) => setForm({ ...form, supportEmail: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Business Phone</label>
                <input
                  type="text"
                  value={form.businessPhone || ''}
                  onChange={(e) => setForm({ ...form, businessPhone: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Operating Hours</label>
                <input
                  type="text"
                  value={form.operatingHours || ''}
                  onChange={(e) => setForm({ ...form, operatingHours: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-4 border-t border-gray-200 pt-4">
              <div>
                <label className="block text-xs font-semibold text-dark">Quotation Validity (Days)</label>
                <input
                  type="number"
                  min="1"
                  value={form.quotationValidityDays ?? 3}
                  onChange={(e) => setForm({ ...form, quotationValidityDays: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Return Window (Hours)</label>
                <input
                  type="number"
                  min="1"
                  value={form.returnWindowHours ?? 24}
                  onChange={(e) => setForm({ ...form, returnWindowHours: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Credit Reminder (Days Before)</label>
                <input
                  type="number"
                  min="0"
                  value={form.creditReminderDaysBefore ?? 3}
                  onChange={(e) => setForm({ ...form, creditReminderDaysBefore: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-dark">Overdue Reminder Interval (Days)</label>
                <input
                  type="number"
                  min="1"
                  value={form.overdueReminderIntervalDays ?? 3}
                  onChange={(e) => setForm({ ...form, overdueReminderIntervalDays: e.target.value })}
                  className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                />
              </div>
            </div>

            <div className="flex flex-wrap gap-6 border-t border-gray-200 pt-4 text-xs font-semibold text-dark">
              <label className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={Boolean(form.purchaseApprovalRequired)}
                  onChange={(e) => setForm({ ...form, purchaseApprovalRequired: e.target.checked })}
                />
                Purchase Approval Required
              </label>
              <label className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={Boolean(form.expenseApprovalRequired)}
                  onChange={(e) => setForm({ ...form, expenseApprovalRequired: e.target.checked })}
                />
                Expense Approval Required
              </label>
              <label className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={Boolean(form.separateExpenseApprover)}
                  onChange={(e) => setForm({ ...form, separateExpenseApprover: e.target.checked })}
                />
                Enforce Expense Separation of Duties
              </label>
              <label className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={Boolean(form.wastageApprovalRequired)}
                  onChange={(e) => setForm({ ...form, wastageApprovalRequired: e.target.checked })}
                />
                Wastage Approval Required
              </label>
            </div>

            <Button type="submit" size="sm" disabled={saving}>
              <Save className="h-4 w-4" /> {saving ? 'Saving...' : 'Save Business Settings'}
            </Button>
          </form>

          {/* Recent ERP Financial Audit Log */}
          <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <h3 className="font-display text-base font-bold text-dark mb-3">Recent ERP Financial &amp; Inventory Audit Log</h3>
            {auditLogs.length === 0 ? (
              <p className="text-xs text-muted">No ERP audit events logged yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-gray-200 text-xs">
                  <thead className="bg-surface text-left font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-3 py-2">Timestamp</th>
                      <th className="px-3 py-2">Actor</th>
                      <th className="px-3 py-2">Action</th>
                      <th className="px-3 py-2">Resource</th>
                      <th className="px-3 py-2">Details</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {auditLogs.map((log) => (
                      <tr key={log.id}>
                        <td className="px-3 py-2 text-muted">{new Date(log.createdAt).toLocaleString()}</td>
                        <td className="px-3 py-2 font-semibold">{log.actorName}</td>
                        <td className="px-3 py-2 font-mono text-primary">{log.action}</td>
                        <td className="px-3 py-2">{log.resourceType} #{log.resourceId}</td>
                        <td className="px-3 py-2 text-muted">{log.newValue || log.reason || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
