import { useCallback, useEffect, useState } from 'react';
import { Banknote } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { DELIVERY_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import ExportDeliveryReportButton from '../../components/delivery/ExportDeliveryReportButton';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function MyCodCollections() {
  const [collections, setCollections] = useState([]);
  const [settlements, setSettlements] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadCod = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [colPage, setPage] = await Promise.all([
        deliveryOpsService.getMyCodCollections({ page: 0, size: 30 }),
        deliveryOpsService.getMyCodSettlements({ page: 0, size: 20 }),
      ]);
      setCollections(colPage?.content || []);
      setSettlements(setPage?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load COD collections and settlements.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadCod();
  }, [loadCod]);

  return (
    <DashboardLayout
      title="My COD Collections & Settlements"
      roleLabel="Delivery Partner"
      breadcrumbs={[{ label: 'Delivery', to: ROUTES.DELIVERY_DASHBOARD }, { label: 'COD Collections' }]}
      navItems={DELIVERY_NAV}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-100 bg-white px-5 py-3.5 shadow-xs">
          <div>
            <h2 className="font-display text-sm font-bold text-dark">COD Collection &amp; Settlement Statement</h2>
            <p className="text-xs text-muted">Download itemized COD cash handovers and settlement references.</p>
          </div>
          <ExportDeliveryReportButton
            defaultFilters={{ paymentMethod: 'CASH_ON_DELIVERY' }}
            reportLinkState={{ paymentMethod: 'CASH_ON_DELIVERY' }}
            onError={setError}
          />
        </div>
        {error && <ErrorMessage message={error} onRetry={loadCod} />}
        {loading ? (
          <LoadingSpinner label="Loading COD ledger..." />
        ) : (
          <>
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <h2 className="font-display text-base font-bold text-dark">Cash on Delivery Collections</h2>
              {collections.length === 0 ? (
                <EmptyState icon={Banknote} title="No COD collections recorded yet" description="Cash collected on assigned wholesale COD deliveries appears here." />
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-gray-200 text-sm">
                    <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                      <tr>
                        <th className="px-3 py-2.5">Tracking #</th>
                        <th className="px-3 py-2.5">Order</th>
                        <th className="px-3 py-2.5">Method</th>
                        <th className="px-3 py-2.5">Status</th>
                        <th className="px-3 py-2.5 text-right">Collected</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                      {collections.map((c) => (
                        <tr key={c.id}>
                          <td className="px-3 py-2.5 font-mono text-xs text-primary">{c.trackingNumber}</td>
                          <td className="px-3 py-2.5">{c.orderNumber}</td>
                          <td className="px-3 py-2.5 text-xs text-muted">{c.collectionMethod}</td>
                          <td className="px-3 py-2.5">
                            <OrderStatusBadge status={c.settled ? 'SETTLED' : c.verificationStatus} />
                          </td>
                          <td className="px-3 py-2.5 text-right font-bold">{formatCurrency(c.collectedAmount)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <h2 className="font-display text-base font-bold text-dark">Verified Mandi Settlements</h2>
              {settlements.length === 0 ? (
                <p className="text-xs text-muted">No batch COD settlements verified yet.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-gray-200 text-sm">
                    <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                      <tr>
                        <th className="px-3 py-2.5">Settlement Ref</th>
                        <th className="px-3 py-2.5">Date</th>
                        <th className="px-3 py-2.5">Method</th>
                        <th className="px-3 py-2.5">Status</th>
                        <th className="px-3 py-2.5 text-right">Settled Amount</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                      {settlements.map((s) => (
                        <tr key={s.id}>
                          <td className="px-3 py-2.5 font-semibold text-primary">{s.settlementReference}</td>
                          <td className="px-3 py-2.5 text-xs text-muted">{s.settlementDate}</td>
                          <td className="px-3 py-2.5 text-xs text-muted">{s.settlementMethod}</td>
                          <td className="px-3 py-2.5"><OrderStatusBadge status={s.status} /></td>
                          <td className="px-3 py-2.5 text-right font-bold">{formatCurrency(s.settledAmount)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </DashboardLayout>
  );
}
