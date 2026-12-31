import { useEffect, useState } from 'react';
import { Download, Shield } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { systemService } from '../../services/systemService';

export default function AccountPrivacy() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [requests, setRequests] = useState([]);
  const [requestType, setRequestType] = useState('DATA_CORRECTION');
  const [reason, setReason] = useState('');
  const [exportedJson, setExportedJson] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    try {
      setRequests(await systemService.getMyPrivacyRequests());
    } catch (err) {
      setError(err?.message || 'Unable to load privacy requests.');
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleExport = async () => {
    setError('');
    try {
      const data = await systemService.exportPersonalData();
      setExportedJson(JSON.stringify(data, null, 2));
      setMessage('Personal data export generated cleanly.');
    } catch (err) {
      setError(err?.message || 'Unable to export personal data.');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    try {
      await systemService.submitPrivacyRequest({ requestType, reason });
      setReason('');
      setMessage('Privacy request submitted cleanly.');
      await load();
    } catch (err) {
      setError(err?.message || 'Unable to submit privacy request.');
    }
  };

  return (
    <DashboardLayout
      title="Privacy & Data Portability"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Account' }, { label: 'Privacy & Data' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        {error && <ErrorMessage message={error} />}
        {message && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-900">{message}</div>}

        <div className="rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="flex items-center gap-2 font-display text-lg font-bold text-dark">
                <Shield className="h-5 w-5 text-emerald-700" /> Download My Account Data
              </h2>
              <p className="mt-1 text-xs text-gray-500">
                Accounting invoices and financial ledgers remain preserved under statutory retention rules even if deletion is requested.
              </p>
            </div>
            <Button variant="primary" size="sm" onClick={handleExport}>
              <Download className="h-4 w-4" /> Export JSON Snapshot
            </Button>
          </div>
          {exportedJson && (
            <pre className="mt-4 max-h-56 overflow-auto rounded-xl bg-gray-900 p-4 text-xs text-emerald-300">{exportedJson}</pre>
          )}
        </div>

        <form onSubmit={handleSubmit} className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-4">
          <h3 className="font-display text-base font-bold text-dark">Submit Privacy / Deletion Request</h3>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <select value={requestType} onChange={(e) => setRequestType(e.target.value)} className="rounded-xl border border-gray-200 px-3 py-2 text-sm">
              <option value="DATA_CORRECTION">Data Correction</option>
              <option value="DATA_EXPORT">Formal Data Copy</option>
              <option value="ACCOUNT_DELETION">Account Closure / Deletion</option>
            </select>
            <input
              type="text"
              required
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Reason or correction details..."
              className="rounded-xl border border-gray-200 px-3 py-2 text-sm sm:col-span-2"
            />
          </div>
          <Button type="submit" variant="primary" size="sm">Submit Request</Button>
        </form>

        <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
              <tr>
                <th className="px-4 py-3">Request Code</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {requests.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-3 font-mono text-xs">{r.requestCode}</td>
                  <td className="px-4 py-3">{r.requestType}</td>
                  <td className="px-4 py-3 font-semibold">{r.requestStatus}</td>
                  <td className="px-4 py-3 text-xs text-gray-600">{r.reason}</td>
                </tr>
              ))}
              {requests.length === 0 && (
                <tr><td colSpan={4} className="px-4 py-5 text-center text-gray-500">No privacy requests submitted yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </DashboardLayout>
  );
}
