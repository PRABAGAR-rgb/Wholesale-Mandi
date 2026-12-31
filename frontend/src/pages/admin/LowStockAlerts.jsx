import { useCallback, useEffect, useState } from 'react';
import { AlertTriangle, CheckCircle2, RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import EmptyState from '../../components/common/EmptyState';
import ErrorMessage from '../../components/common/ErrorMessage';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import Pagination from '../../components/common/Pagination';
import { useAuth } from '../../hooks/useAuth';
import { inventoryService } from '../../services/inventoryService';

export default function LowStockAlerts() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [alerts, setAlerts] = useState([]);
  const [alertStatus, setAlertStatus] = useState('OPEN');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadAlerts = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await inventoryService.listAlerts('admin', {
        alertStatus: alertStatus || undefined,
        page,
        size: 20,
      });
      setAlerts(data?.content || []);
      setTotalPages(data?.totalPages || 0);
    } catch (err) {
      setError(err?.message || 'Unable to load inventory alerts.');
    } finally {
      setLoading(false);
    }
  }, [alertStatus, page]);

  useEffect(() => {
    loadAlerts();
  }, [loadAlerts]);

  const handleUpdateStatus = async (id, status) => {
    try {
      await inventoryService.updateAlertStatus('admin', id, status);
      await loadAlerts();
    } catch (err) {
      setError(err?.message || 'Unable to update alert status.');
    }
  };

  return (
    <DashboardLayout
      title="Low-Stock & Expiry Alerts"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Admin' }, { label: 'Inventory' }, { label: 'Alerts' }]}
      navItems={navItems}
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <select
            value={alertStatus}
            onChange={(e) => {
              setAlertStatus(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
          >
            <option value="">All Statuses</option>
            <option value="OPEN">Open Alerts</option>
            <option value="ACKNOWLEDGED">Acknowledged</option>
            <option value="RESOLVED">Resolved</option>
          </select>
          <Button variant="outline" size="sm" onClick={loadAlerts}>
            <RefreshCw className="h-4 w-4" /> Refresh
          </Button>
        </div>

        {error && <ErrorMessage message={error} onRetry={loadAlerts} />}

        {loading ? (
          <LoadingSpinner label="Loading inventory alerts..." />
        ) : alerts.length === 0 ? (
          <EmptyState
            icon={AlertTriangle}
            title="No inventory alerts"
            description="All tracked products are healthy or alerts have been resolved."
          />
        ) : (
          <div className="space-y-3">
            {alerts.map((a) => (
              <div
                key={a.id}
                className="flex flex-col justify-between gap-3 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm sm:flex-row sm:items-center"
              >
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-800">
                      {a.alertType}
                    </span>
                    <span className="font-bold text-dark">{a.productName}</span>
                    <span className="font-mono text-xs text-muted">({a.productSku})</span>
                  </div>
                  <p className="mt-1 text-sm text-gray-700">{a.message}</p>
                  <p className="mt-1 text-xs text-muted">
                    Supplier: {a.supplierName} · Created: {new Date(a.createdAt).toLocaleString()}
                  </p>
                </div>

                <div className="flex items-center gap-2">
                  {a.alertStatus === 'OPEN' && (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => handleUpdateStatus(a.id, 'ACKNOWLEDGED')}
                    >
                      Acknowledge
                    </Button>
                  )}
                  {a.alertStatus !== 'RESOLVED' && (
                    <Button
                      variant="primary"
                      size="sm"
                      onClick={() => handleUpdateStatus(a.id, 'RESOLVED')}
                    >
                      <CheckCircle2 className="h-4 w-4" /> Resolve
                    </Button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}

        <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />
      </div>
    </DashboardLayout>
  );
}
