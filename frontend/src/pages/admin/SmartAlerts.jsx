import { useEffect, useState } from 'react';
import { Bell, RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { forecastService } from '../../services/forecastService';

export default function SmartAlerts() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [alerts, setAlerts] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');

  const load = async (st = statusFilter) => {
    setLoading(true);
    setError('');
    try {
      setAlerts(await forecastService.getAlerts(st || undefined));
    } catch (err) {
      setError(err?.message || 'Unable to load smart alerts.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleScan = async () => {
    setScanning(true);
    try {
      setAlerts(await forecastService.scanAlerts());
    } catch (err) {
      setError(err?.message || 'Anomaly scan failed.');
    } finally {
      setScanning(false);
    }
  };

  const act = async (fn, id) => {
    try {
      await fn(id, 'Updated via Smart Alerts console');
      await load();
    } catch (err) {
      setError(err?.message || 'Failed to update alert status.');
    }
  };

  return (
    <DashboardLayout
      title="Smart Business Alerts & Anomaly Monitor"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Intelligence' }, { label: 'Smart Alerts' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              load(e.target.value);
            }}
            className="rounded-lg border border-gray-200 px-3 py-1.5 text-sm"
          >
            <option value="">All Alert Statuses</option>
            <option value="OPEN">OPEN</option>
            <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
            <option value="RESOLVED">RESOLVED</option>
            <option value="DISMISSED">DISMISSED</option>
          </select>
          <Button variant="primary" size="sm" onClick={handleScan} disabled={scanning}>
            <RefreshCw className={`h-4 w-4 ${scanning ? 'animate-spin' : ''}`} />
            Scan Anomalies & Alerts
          </Button>
        </div>

        {loading ? (
          <LoadingSpinner label="Loading business intelligence alerts..." />
        ) : error ? (
          <ErrorMessage message={error} onRetry={() => load()} />
        ) : (
          <div className="space-y-3">
            {alerts.map((a) => (
              <div key={a.id} className="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
                <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
                  <div>
                    <div className="flex items-center gap-2">
                      <Bell className="h-4 w-4 text-emerald-700" />
                      <span className="rounded bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">{a.severity}</span>
                      <span className="rounded bg-gray-100 px-2 py-0.5 text-xs font-semibold text-gray-700">{a.status}</span>
                      <h4 className="font-semibold text-gray-900">{a.title}</h4>
                    </div>
                    <p className="mt-1 text-sm text-gray-600">{a.description}</p>
                    {a.recommendedAction && (
                      <p className="mt-1 text-xs font-medium text-emerald-800">Recommended Action: {a.recommendedAction}</p>
                    )}
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {a.status === 'OPEN' && (
                      <Button size="sm" variant="outline" onClick={() => act(forecastService.acknowledgeAlert, a.id)}>
                        Acknowledge
                      </Button>
                    )}
                    {(a.status === 'OPEN' || a.status === 'ACKNOWLEDGED') && (
                      <>
                        <Button size="sm" variant="primary" onClick={() => act(forecastService.resolveAlert, a.id)}>
                          Resolve
                        </Button>
                        <Button size="sm" variant="outline" onClick={() => act(forecastService.dismissAlert, a.id)}>
                          Dismiss
                        </Button>
                      </>
                    )}
                  </div>
                </div>
              </div>
            ))}
            {alerts.length === 0 && (
              <div className="rounded-2xl border border-gray-100 bg-white p-8 text-center text-sm text-gray-500">
                No alerts match the current filter.
              </div>
            )}
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
