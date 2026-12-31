import { useEffect, useState } from 'react';
import { Download, FileSpreadsheet, FileText } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { reportService } from '../../services/reportService';
import { triggerBlobDownload } from '../../utils/downloadBlob';

export default function ReportCenter() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [templates, setTemplates] = useState([]);
  const [jobs, setJobs] = useState([]);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [downloadingKey, setDownloadingKey] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [t, j] = await Promise.all([reportService.getTemplates(), reportService.getJobs()]);
      setTemplates(t || []);
      setJobs(j || []);
    } catch (err) {
      setError(err?.message || 'Unable to load BI Report Center.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const exportReport = async (reportType, reportFormat) => {
    setDownloadingKey(`${reportType}-${reportFormat}`);
    setError('');
    try {
      const res = await reportService.generateAndDownloadReport({
        reportType,
        reportFormat,
        fromDate: fromDate || null,
        toDate: toDate || null,
      });
      const ext = reportFormat === 'EXCEL' ? 'xlsx' : reportFormat.toLowerCase();
      triggerBlobDownload(res, `${reportType.toLowerCase()}.${ext}`);
      await load();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Report export failed or permission denied.');
    } finally {
      setDownloadingKey('');
    }
  };

  return (
    <DashboardLayout
      title="Wholesale BI Report Center (PDF, Excel & CSV)"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Reports' }, { label: 'Report Center' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <span className="text-xs font-semibold text-gray-600">Optional Date Filter:</span>
          <input type="date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} className="rounded-lg border border-gray-200 px-3 py-1.5 text-xs" />
          <input type="date" value={toDate} onChange={(e) => setToDate(e.target.value)} className="rounded-lg border border-gray-200 px-3 py-1.5 text-xs" />
        </div>

        {loading ? (
          <LoadingSpinner label="Loading BI report templates..." />
        ) : (
          <>
            {error && <ErrorMessage message={error} onRetry={load} />}
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
              {templates.map((t) => (
                <div key={t.templateCode} className="flex flex-col justify-between rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                  <div>
                    <h3 className="font-display text-sm font-bold text-gray-900">{t.displayName}</h3>
                    <p className="mt-1 text-xs text-gray-500">{t.description}</p>
                    <p className="mt-2 font-mono text-[10px] text-gray-400">Perm: {t.requiredPermission}</p>
                  </div>
                  <div className="mt-4 flex flex-wrap gap-2">
                    <Button size="sm" variant="primary" disabled={!!downloadingKey} onClick={() => exportReport(t.reportType, 'PDF')}>
                      <FileText className="h-3.5 w-3.5" /> PDF
                    </Button>
                    <Button size="sm" variant="outline" disabled={!!downloadingKey} onClick={() => exportReport(t.reportType, 'EXCEL')}>
                      <FileSpreadsheet className="h-3.5 w-3.5" /> Excel
                    </Button>
                    <Button size="sm" variant="outline" disabled={!!downloadingKey} onClick={() => exportReport(t.reportType, 'CSV')}>
                      <Download className="h-3.5 w-3.5" /> CSV
                    </Button>
                  </div>
                </div>
              ))}
            </div>

            <div className="overflow-x-auto rounded-2xl border border-gray-100 bg-white shadow-sm">
              <div className="border-b border-gray-100 px-5 py-3">
                <h3 className="font-display text-base font-bold text-dark">Recent Generated Reports</h3>
              </div>
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-emerald-50/70 text-left text-xs font-semibold uppercase text-emerald-900">
                  <tr>
                    <th className="px-4 py-3">Job Code</th>
                    <th className="px-4 py-3">Report</th>
                    <th className="px-4 py-3">Format</th>
                    <th className="px-4 py-3">Period</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Rows</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {jobs.map((j) => (
                    <tr key={j.id}>
                      <td className="px-4 py-3 font-mono text-xs">{j.jobCode}</td>
                      <td className="px-4 py-3">{j.reportType}</td>
                      <td className="px-4 py-3">{j.reportFormat}</td>
                      <td className="px-4 py-3 text-xs">{j.fromDate} → {j.toDate}</td>
                      <td className="px-4 py-3 text-xs font-semibold">{j.jobStatus}</td>
                      <td className="px-4 py-3">{j.rowCount ?? '-'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>
    </DashboardLayout>
  );
}
