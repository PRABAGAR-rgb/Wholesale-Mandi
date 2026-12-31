import { useEffect, useState } from 'react';
import { Mail, Play } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { reportService } from '../../services/reportService';

export default function ScheduledReports() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [schedules, setSchedules] = useState([]);
  const [executions, setExecutions] = useState([]);
  const [scheduleName, setScheduleName] = useState('');
  const [reportType, setReportType] = useState('EXECUTIVE_DAILY_DIGEST');
  const [reportFormat, setReportFormat] = useState('PDF');
  const [frequency, setFrequency] = useState('DAILY');
  const [recipientEmails, setRecipientEmails] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [s, ex] = await Promise.all([reportService.getSchedules(), reportService.getExecutionHistory()]);
      setSchedules(s || []);
      setExecutions(ex || []);
    } catch (err) {
      setError(err?.message || 'Unable to load scheduled reports.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleCreate = async (e) => {
    e.preventDefault();
    try {
      await reportService.createSchedule({ scheduleName, reportType, reportFormat, frequency, recipientEmails, enabled: true });
      setScheduleName('');
      setRecipientEmails('');
      await load();
    } catch (err) {
      setError(err?.message || 'Failed to create report schedule.');
    }
  };

  const handleRunNow = async (id) => {
    try {
      await reportService.runScheduleNow(id);
      await load();
    } catch (err) {
      setError(err?.message || 'Failed to trigger scheduled delivery.');
    }
  };

  return (
    <DashboardLayout
      title="Automated Scheduled Email Reports"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Reports' }, { label: 'Scheduled Reports' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <form onSubmit={handleCreate} className="grid grid-cols-1 gap-3 rounded-2xl border border-emerald-100 bg-white p-5 shadow-sm sm:grid-cols-2 lg:grid-cols-5">
          <input
            type="text"
            required
            placeholder="Schedule name"
            value={scheduleName}
            onChange={(e) => setScheduleName(e.target.value)}
            className="rounded-lg border border-gray-200 px-3 py-2 text-sm"
          />
          <select value={reportType} onChange={(e) => setReportType(e.target.value)} className="rounded-lg border border-gray-200 px-3 py-2 text-sm">
            <option value="EXECUTIVE_DAILY_DIGEST">Executive Daily Digest</option>
            <option value="DAILY_SALES_SUMMARY">Daily Sales Summary</option>
            <option value="PROFIT_AND_LOSS_STATEMENT">Profit & Loss Statement</option>
            <option value="LOW_STOCK_AND_EXPIRY_RISK_REPORT">Low Stock & Expiry Risk</option>
            <option value="DEMAND_FORECAST_REPORT">Demand Forecast Report</option>
          </select>
          <select value={reportFormat} onChange={(e) => setReportFormat(e.target.value)} className="rounded-lg border border-gray-200 px-3 py-2 text-sm">
            <option value="PDF">PDF</option>
            <option value="EXCEL">EXCEL</option>
            <option value="CSV">CSV</option>
          </select>
          <select value={frequency} onChange={(e) => setFrequency(e.target.value)} className="rounded-lg border border-gray-200 px-3 py-2 text-sm">
            <option value="DAILY">DAILY</option>
            <option value="WEEKLY">WEEKLY</option>
            <option value="MONTHLY">MONTHLY</option>
          </select>
          <div className="flex gap-2">
            <input
              type="text"
              required
              placeholder="Admin email(s)"
              value={recipientEmails}
              onChange={(e) => setRecipientEmails(e.target.value)}
              className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm"
            />
            <Button type="submit" variant="primary" size="sm">Create</Button>
          </div>
        </form>

        {error && <ErrorMessage message={error} onRetry={load} />}
        {loading ? (
          <LoadingSpinner label="Loading schedules & delivery logs..." />
        ) : (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <div className="border-b border-gray-100 px-4 py-3 font-bold text-dark">Active Schedules</div>
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-emerald-50/70">
                  <tr>
                    <th className="px-3 py-2 text-left">Name</th>
                    <th className="px-3 py-2 text-left">Report</th>
                    <th className="px-3 py-2 text-left">Freq</th>
                    <th className="px-3 py-2 text-left">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {schedules.map((s) => (
                    <tr key={s.id}>
                      <td className="px-3 py-2 font-medium">{s.scheduleName}</td>
                      <td className="px-3 py-2">{s.reportType} ({s.reportFormat})</td>
                      <td className="px-3 py-2">{s.frequency}</td>
                      <td className="px-3 py-2">
                        <Button size="sm" variant="outline" onClick={() => handleRunNow(s.id)}>
                          <Play className="h-3 w-3" /> Send Now
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <div className="flex items-center gap-2 border-b border-gray-100 px-4 py-3 font-bold text-dark">
                <Mail className="h-4 w-4 text-emerald-700" /> Email Delivery History
              </div>
              <table className="min-w-full divide-y divide-gray-200 text-xs">
                <thead className="bg-emerald-50/70">
                  <tr>
                    <th className="px-3 py-2 text-left">Report</th>
                    <th className="px-3 py-2 text-left">Status</th>
                    <th className="px-3 py-2 text-left">Sent / Skipped</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {executions.map((ex) => (
                    <tr key={ex.id}>
                      <td className="px-3 py-2">{ex.reportType}</td>
                      <td className="px-3 py-2 font-semibold">{ex.executionStatus}</td>
                      <td className="px-3 py-2">{ex.sentCount} sent · {ex.skippedUnverifiedCount} skipped</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
