import { useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { analyticsService } from '../../services/analyticsService';

export default function AnalyticsJobs() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [jobs, setJobs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setJobs(await analyticsService.getAnalyticsJobs());
    } catch (err) {
      setError(err?.message || 'Unable to load analytics job execution history.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleRun = async () => {
    setRunning(true);
    try {
      await analyticsService.triggerAggregationJob();
      await load();
    } catch (err) {
      setError(err?.message || 'Failed to trigger daily BI aggregation.');
    } finally {
      setRunning(false);
    }
  };

  return (
    <DashboardLayout
      title="Analytics Snapshot Jobs"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Analytics' }, { label: 'Jobs' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex justify-end rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <Button variant="primary" size="sm" onClick={handleRun} disabled={running}>
            <RefreshCw className={`h-4 w-4 ${running ? 'animate-spin' : ''}`} />
            Run Daily BI Aggregation Now
          </Button>
        </div>

        {loading ? (
          <LoadingSpinner label="Loading BI job execution log..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                <tr>
                  <th className="px-4 py-3">Job Name</th>
                  <th className="px-4 py-3">Run Key</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Records</th>
                  <th className="px-4 py-3">Duration (ms)</th>
                  <th className="px-4 py-3">Summary</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {jobs.map((j) => (
                  <tr key={j.id} className="hover:bg-gray-50">
                    <td className="px-4 py-3 font-medium">{j.jobName}</td>
                    <td className="px-4 py-3 font-mono text-xs">{j.runKey}</td>
                    <td className="px-4 py-3">
                      <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        j.jobStatus === 'SUCCESS' ? 'bg-emerald-100 text-emerald-800' : 'bg-red-100 text-red-700'
                      }`}>{j.jobStatus}</span>
                    </td>
                    <td className="px-4 py-3">{j.recordsProcessed}</td>
                    <td className="px-4 py-3">{j.durationMs}</td>
                    <td className="px-4 py-3 text-xs text-gray-600">{j.summaryMessage || j.errorMessage}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
