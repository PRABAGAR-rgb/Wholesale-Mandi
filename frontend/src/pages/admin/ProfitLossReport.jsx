import { useCallback, useEffect, useState } from 'react';
import { Download, Printer, RefreshCw } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import Button from '../../components/common/Button';
import { useAuth } from '../../hooks/useAuth';
import { erpService } from '../../services/erpService';
import { formatCurrency } from '../../utils/currencyFormatter';

export default function ProfitLossReport() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [tab, setTab] = useState('PNL');
  const [fromDate, setFromDate] = useState(() => {
    const d = new Date();
    d.setDate(d.getDate() - 29);
    return d.toISOString().slice(0, 10);
  });
  const [toDate, setToDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [pnl, setPnl] = useState(null);
  const [valuation, setValuation] = useState([]);
  const [quotesSummary, setQuotesSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadReports = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [pnlRes, valRes, qtRes] = await Promise.all([
        erpService.getProfitLossReport({ fromDate, toDate }),
        erpService.getStockValuation().catch(() => []),
        erpService.getQuotationConversionReport().catch(() => null),
      ]);
      setPnl(pnlRes);
      setValuation(valRes);
      setQuotesSummary(qtRes);
    } catch (err) {
      setError(err?.message || 'Unable to generate financial reports.');
    } finally {
      setLoading(false);
    }
  }, [fromDate, toDate]);

  useEffect(() => {
    loadReports();
  }, [loadReports]);

  const handleExportCsv = async () => {
    try {
      const blob = await erpService.exportProfitLossCsv({ fromDate, toDate });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `freshbulk-profit-loss-${fromDate}-${toDate}.csv`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.message || 'Unable to export Profit & Loss CSV.');
    }
  };

  return (
    <DashboardLayout
      title="Profit, Loss & Financial Reports"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Reports' }, { label: 'Profit & Loss Statement' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-xs">
          <div className="flex flex-wrap gap-2">
            {[
              { id: 'PNL', label: 'Profit & Loss Statement' },
              { id: 'VALUATION', label: 'Inventory Stock Valuation' },
              { id: 'QUOTES', label: 'Quotation Conversion' },
            ].map((t) => (
              <button
                key={t.id}
                type="button"
                onClick={() => setTab(t.id)}
                className={`rounded-xl px-3.5 py-2 text-xs font-semibold ${
                  tab === t.id ? 'bg-primary text-white' : 'border border-gray-200 text-dark'
                }`}
              >
                {t.label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <input
              type="date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
              className="rounded-xl border border-gray-200 px-3 py-1.5 text-xs"
            />
            <span className="text-xs text-muted">to</span>
            <input
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              className="rounded-xl border border-gray-200 px-3 py-1.5 text-xs"
            />
            <Button variant="outline" size="sm" onClick={loadReports}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
            <Button variant="outline" size="sm" onClick={handleExportCsv}>
              <Download className="h-3.5 w-3.5" /> Export P&amp;L CSV
            </Button>
            <Button variant="ghost" size="sm" onClick={() => window.print()}>
              <Printer className="h-3.5 w-3.5" /> Print
            </Button>
          </div>
        </div>

        {error && <ErrorMessage message={error} onRetry={loadReports} />}

        {loading ? (
          <LoadingSpinner label="Computing financial statements..." />
        ) : tab === 'PNL' && pnl ? (
          <div className="space-y-6">
            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-3 text-sm">
                <h2 className="font-display text-lg font-bold text-dark">
                  Income &amp; Margin Statement ({pnl.fromDate} to {pnl.toDate})
                </h2>
                <p className="text-xs text-muted">
                  Revenue Policy: {pnl.revenueRecognitionPolicy} · Costing: {pnl.inventoryCostingPolicy}
                </p>
                <div className="space-y-2 border-t border-gray-200 pt-3">
                  <div className="flex justify-between">
                    <span className="text-muted">Recognized Gross Sales (Delivered)</span>
                    <span className="font-semibold">{formatCurrency(pnl.recognizedGrossSales)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted">Less: Sales Discounts</span>
                    <span>-{formatCurrency(pnl.salesDiscounts)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted">Less: Customer Return Credits</span>
                    <span>-{formatCurrency(pnl.customerReturnCredits)}</span>
                  </div>
                  <div className="flex justify-between border-t border-gray-100 pt-2 font-bold text-dark">
                    <span>Net Sales</span>
                    <span>{formatCurrency(pnl.netSales)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted">Less: Cost of Goods Sold (FEFO / Landed Batch Cost)</span>
                    <span>-{formatCurrency(pnl.costOfGoodsSold)}</span>
                  </div>
                  <div className="flex justify-between border-t border-gray-200 pt-2 font-bold text-primary">
                    <span>Gross Profit ({pnl.grossMarginPercent}%)</span>
                    <span>{formatCurrency(pnl.grossProfit)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted">Less: Approved Operating Expenses</span>
                    <span>-{formatCurrency(pnl.operatingExpenses)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted">Less: Recognized Stock Wastage Loss</span>
                    <span>-{formatCurrency(pnl.recognizedWastageLoss)}</span>
                  </div>
                  <div className="flex justify-between border-t-2 border-primary pt-2 text-base font-bold text-dark">
                    <span>Operating Profit / (Loss)</span>
                    <span className={Number(pnl.operatingProfit) >= 0 ? 'text-primary' : 'text-danger'}>
                      {formatCurrency(pnl.operatingProfit)}
                    </span>
                  </div>
                </div>
              </div>

              <div className="space-y-6">
                <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-2 text-sm">
                  <h3 className="font-display text-base font-bold text-dark">Cashflow &amp; Balance Snapshot</h3>
                  <div className="flex justify-between"><span className="text-muted">Placed Order Pipeline</span><span>{formatCurrency(pnl.placedOrderValue)}</span></div>
                  <div className="flex justify-between"><span className="text-muted">Collected Customer Payments</span><span className="font-bold text-primary">{formatCurrency(pnl.collectedPayments)}</span></div>
                  <div className="flex justify-between"><span className="text-muted">Outstanding Customer Receivables</span><span className="font-semibold text-accent">{formatCurrency(pnl.outstandingReceivables)}</span></div>
                  <div className="flex justify-between"><span className="text-muted">Outstanding Supplier Payables</span><span className="font-semibold text-danger">{formatCurrency(pnl.outstandingSupplierPayables)}</span></div>
                </div>

                <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
                  <h3 className="font-display text-base font-bold text-dark mb-3">Expense Categories Breakdown</h3>
                  {(pnl.expenseCategories || []).length === 0 ? (
                    <p className="text-xs text-muted">No approved operating expenses in this date window.</p>
                  ) : (
                    <div className="space-y-2 text-xs">
                      {pnl.expenseCategories.map((cat) => (
                        <div key={cat.label} className="flex justify-between rounded-lg bg-surface px-3 py-2">
                          <span className="font-semibold text-dark">{cat.label} ({cat.count})</span>
                          <span className="font-bold">{formatCurrency(cat.amount)}</span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        ) : tab === 'VALUATION' ? (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white shadow-xs">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-surface text-left text-xs font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Vegetable / SKU</th>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3 text-right">Available Qty</th>
                  <th className="px-4 py-3 text-right">Reserved Qty</th>
                  <th className="px-4 py-3 text-right">Weighted Landed Cost</th>
                  <th className="px-4 py-3 text-right">Stock Valuation</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {valuation.map((v) => (
                  <tr key={v.productId}>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-dark">{v.productName}</p>
                      <p className="font-mono text-xs text-muted">{v.sku}</p>
                    </td>
                    <td className="px-4 py-3 text-xs">{v.categoryName}</td>
                    <td className="px-4 py-3 text-right font-semibold">{v.availableQuantity}</td>
                    <td className="px-4 py-3 text-right text-muted">{v.reservedQuantity}</td>
                    <td className="px-4 py-3 text-right">{formatCurrency(v.weightedLandedUnitCost)}</td>
                    <td className="px-4 py-3 text-right font-bold text-primary">{formatCurrency(v.totalValuation)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : quotesSummary ? (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-5">
            <div className="rounded-2xl border border-gray-200 bg-white p-5"><p className="text-xs text-muted">Total RFQs</p><p className="mt-1 font-display text-2xl font-bold">{quotesSummary.totalQuotations}</p></div>
            <div className="rounded-2xl border border-gray-200 bg-white p-5"><p className="text-xs text-muted">Quoted</p><p className="mt-1 font-display text-2xl font-bold">{quotesSummary.quotedCount}</p></div>
            <div className="rounded-2xl border border-gray-200 bg-white p-5"><p className="text-xs text-muted">Converted Orders</p><p className="mt-1 font-display text-2xl font-bold text-primary">{quotesSummary.convertedCount}</p></div>
            <div className="rounded-2xl border border-gray-200 bg-white p-5"><p className="text-xs text-muted">Conversion Rate</p><p className="mt-1 font-display text-2xl font-bold text-primary">{quotesSummary.conversionRatePercent}%</p></div>
            <div className="rounded-2xl border border-gray-200 bg-white p-5"><p className="text-xs text-muted">Converted Value</p><p className="mt-1 font-display text-2xl font-bold">{formatCurrency(quotesSummary.convertedOrderTotal)}</p></div>
          </div>
        ) : null}
      </div>
    </DashboardLayout>
  );
}
