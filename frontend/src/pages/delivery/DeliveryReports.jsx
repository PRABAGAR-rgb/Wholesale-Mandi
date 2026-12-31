import { useCallback, useEffect, useMemo, useState } from 'react';
import { useLocation } from 'react-router-dom';
import {
  Banknote,
  Calendar,
  CheckCircle2,
  ClipboardList,
  Download,
  FileSpreadsheet,
  FileText,
  Filter,
  History,
  IndianRupee,
  Loader2,
  Printer,
  RotateCcw,
  ShieldCheck,
  Truck,
  XCircle,
} from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import StatCard from '../../components/dashboard/StatCard';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import EmptyState from '../../components/common/EmptyState';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { useAuth } from '../../hooks/useAuth';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';
import { triggerBlobDownload } from '../../utils/downloadBlob';

const DATE_PRESETS = [
  { value: 'TODAY', label: 'Today' },
  { value: 'YESTERDAY', label: 'Yesterday' },
  { value: 'THIS_WEEK', label: 'This Week' },
  { value: 'THIS_MONTH', label: 'This Month' },
  { value: 'LAST_MONTH', label: 'Last Month' },
  { value: 'CUSTOM', label: 'Custom Date Range' },
  { value: 'ALL_TIME', label: 'All Time' },
];

const DELIVERY_STATUS_OPTIONS = [
  { value: '', label: 'All Delivery Statuses' },
  { value: 'DELIVERED', label: 'Delivered' },
  { value: 'OUT_FOR_DELIVERY', label: 'Out For Delivery' },
  { value: 'IN_TRANSIT', label: 'In Transit' },
  { value: 'PICKED_UP', label: 'Picked Up' },
  { value: 'ASSIGNED', label: 'Assigned' },
  { value: 'ACCEPTED', label: 'Accepted' },
  { value: 'ARRIVED', label: 'Arrived' },
  { value: 'RESCHEDULED', label: 'Rescheduled' },
  { value: 'DELIVERY_FAILED', label: 'Delivery Failed' },
  { value: 'FAILED', label: 'Failed' },
  { value: 'RETURNED', label: 'Returned' },
  { value: 'RETURN_TO_WAREHOUSE', label: 'Return to Warehouse' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

const PAYMENT_METHOD_OPTIONS = [
  { value: '', label: 'All Payment Methods' },
  { value: 'CASH_ON_DELIVERY', label: 'Cash on Delivery (COD)' },
  { value: 'RAZORPAY_ONLINE', label: 'Razorpay Online' },
  { value: 'BUSINESS_CREDIT', label: 'Business Credit' },
  { value: 'CREDIT', label: 'Customer Credit' },
  { value: 'UPI', label: 'UPI' },
  { value: 'CARD', label: 'Debit / Credit Card' },
  { value: 'NET_BANKING', label: 'Net Banking' },
  { value: 'BANK_TRANSFER', label: 'Bank Transfer' },
];

const COD_SETTLEMENT_OPTIONS = [
  { value: 'ALL', label: 'All Settlement States' },
  { value: 'SETTLED', label: 'Settled' },
  { value: 'PENDING_SETTLEMENT', label: 'Pending Settlement' },
  { value: 'PARTIALLY_SETTLED', label: 'Partially Settled' },
  { value: 'UNCOLLECTED', label: 'Uncollected COD' },
  { value: 'REVERSED', label: 'Reversed' },
  { value: 'NON_COD', label: 'Online / Credit (Non-COD)' },
];

function formatDateTime(value) {
  if (!value) return '—';
  try {
    return new Intl.DateTimeFormat('en-IN', {
      dateStyle: 'medium',
      timeStyle: 'short',
    }).format(new Date(value));
  } catch {
    return String(value);
  }
}

export default function DeliveryReports({ adminMode = false }) {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);
  const location = useLocation();
  const initialState = location.state || {};

  const [partners, setPartners] = useState([]);
  const [selectedPartnerId, setSelectedPartnerId] = useState(
    initialState.partnerProfileId ? String(initialState.partnerProfileId) : ''
  );

  const [datePreset, setDatePreset] = useState(initialState.datePreset || 'ALL_TIME');
  const [fromDate, setFromDate] = useState(initialState.fromDate || '');
  const [toDate, setToDate] = useState(initialState.toDate || '');
  const [deliveryStatus, setDeliveryStatus] = useState(initialState.deliveryStatus || '');
  const [paymentMethod, setPaymentMethod] = useState(initialState.paymentMethod || '');
  const [codSettlementStatus, setCodSettlementStatus] = useState(initialState.codSettlementStatus || 'ALL');

  const [report, setReport] = useState(null);
  const [auditLogs, setAuditLogs] = useState([]);
  const [showAuditLogs, setShowAuditLogs] = useState(false);

  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState('');
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const activeParams = useMemo(
    () => ({
      datePreset,
      fromDate: datePreset === 'CUSTOM' ? fromDate : undefined,
      toDate: datePreset === 'CUSTOM' ? toDate : undefined,
      deliveryStatus: deliveryStatus || undefined,
      paymentMethod: paymentMethod || undefined,
      codSettlementStatus: codSettlementStatus || 'ALL',
    }),
    [datePreset, fromDate, toDate, deliveryStatus, paymentMethod, codSettlementStatus]
  );

  useEffect(() => {
    if (!adminMode) return;
    let active = true;
    deliveryOpsService
      .getPartners({ page: 0, size: 100 })
      .then((res) => {
        if (!active) return;
        const list = res?.content || [];
        setPartners(list);
        if (!selectedPartnerId && list.length > 0) {
          setSelectedPartnerId(String(list[0].profileId));
        } else if (list.length === 0) {
          setLoading(false);
        }
      })
      .catch((err) => {
        if (!active) return;
        setError(err?.message || 'Unable to load delivery partners list.');
        setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [adminMode, selectedPartnerId]);

  const loadReport = useCallback(
    async (overrideParams = null) => {
      if (adminMode && !selectedPartnerId) {
        return;
      }
      const query = overrideParams || activeParams;
      if (query.datePreset === 'CUSTOM' && !query.fromDate && !query.toDate) {
        setError('Please select a start date or end date for Custom Date Range.');
        return;
      }
      setLoading(true);
      setError('');
      try {
        const data = adminMode
          ? await deliveryOpsService.getAdminDeliveryPartnerReport(Number(selectedPartnerId), query)
          : await deliveryOpsService.getMyDeliveryReport(query);
        setReport(data);

        if (adminMode) {
          const auditPage = await deliveryOpsService
            .getDeliveryReportAuditLogs({ partnerProfileId: Number(selectedPartnerId), page: 0, size: 15 })
            .catch(() => null);
          setAuditLogs(auditPage?.content || []);
        }
      } catch (err) {
        setError(err?.message || 'Unable to generate delivery report.');
      } finally {
        setLoading(false);
      }
    },
    [adminMode, selectedPartnerId, activeParams]
  );

  useEffect(() => {
    if (!adminMode || selectedPartnerId) {
      if (datePreset !== 'CUSTOM' || fromDate || toDate) {
        loadReport();
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [adminMode, selectedPartnerId, datePreset, deliveryStatus, paymentMethod, codSettlementStatus]);

  const handleResetFilters = () => {
    setDatePreset('ALL_TIME');
    setFromDate('');
    setToDate('');
    setDeliveryStatus('');
    setPaymentMethod('');
    setCodSettlementStatus('ALL');
    setFeedback('');
    loadReport({
      datePreset: 'ALL_TIME',
      codSettlementStatus: 'ALL',
    });
  };

  const handleExport = async (format, ext) => {
    if (adminMode && !selectedPartnerId) return;
    setExporting(format);
    setError('');
    setFeedback('');
    try {
      const params = { ...activeParams, format };
      const response = adminMode
        ? await deliveryOpsService.exportAdminDeliveryPartnerReport(Number(selectedPartnerId), params)
        : await deliveryOpsService.exportMyDeliveryReport(params);
      const partnerSlug = (report?.deliveryPartnerCode || 'partner').toLowerCase();
      triggerBlobDownload(response, `delivery-report-${partnerSlug}.${ext}`);
      setFeedback(`Exported ${format} report successfully and recorded in export audit log.`);
      if (adminMode) {
        const auditPage = await deliveryOpsService
          .getDeliveryReportAuditLogs({ partnerProfileId: Number(selectedPartnerId), page: 0, size: 15 })
          .catch(() => null);
        if (auditPage) setAuditLogs(auditPage.content || []);
      }
    } catch (err) {
      setError(err?.message || `Failed to export ${format} report.`);
    } finally {
      setExporting('');
    }
  };

  const handlePrint = async () => {
    if (!adminMode) {
      deliveryOpsService.recordMyPrintAudit(activeParams).catch(() => null);
    }
    if (typeof window !== 'undefined' && typeof window.print === 'function') {
      window.print();
    }
  };

  const summary = report?.summary;
  const orders = report?.orders || [];
  const settlements = report?.settlements || [];

  return (
    <DashboardLayout
      title={adminMode ? 'Delivery Partner Reports Review' : 'Delivery Reports & COD Statement'}
      roleLabel={roleLabel}
      breadcrumbs={
        adminMode
          ? [{ label: 'Admin', to: ROUTES.ADMIN_DASHBOARD }, { label: 'Partner Delivery Reports' }]
          : [{ label: 'Delivery', to: ROUTES.DELIVERY_DASHBOARD }, { label: 'Delivery Reports' }]
      }
      navItems={navItems}
    >
      <div className="space-y-6">
        {/* Top Action & Admin Selector Bar */}
        <div className="flex flex-col gap-4 rounded-2xl border border-emerald-100 bg-white p-5 shadow-xs lg:flex-row lg:items-center lg:justify-between print:hidden">
          <div className="space-y-1">
            <h2 className="font-display text-lg font-bold text-dark">
              {adminMode ? 'Audit Delivery Partner Order & COD Reports' : 'Assigned Delivery History & COD Report'}
            </h2>
            <p className="text-xs text-muted">
              Verified backend MySQL totals using BigDecimal. Online-paid &amp; credit orders are isolated from COD cash collections.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {adminMode && (
              <select
                aria-label="Select Delivery Partner"
                value={selectedPartnerId}
                onChange={(e) => setSelectedPartnerId(e.target.value)}
                className="min-h-[40px] rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs font-medium text-dark focus:border-primary focus:outline-none"
              >
                <option value="">Select Delivery Partner...</option>
                {partners.map((p) => (
                  <option key={p.profileId} value={p.profileId}>
                    {p.fullName} (DP-{String(p.profileId).padStart(5, '0')}) — {p.vehicleNumber}
                  </option>
                ))}
              </select>
            )}

            <button
              type="button"
              disabled={!report || Boolean(exporting)}
              onClick={() => handleExport('PDF', 'pdf')}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-primary px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-primary-dark disabled:opacity-50 cursor-pointer"
            >
              {exporting === 'PDF' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileText className="h-3.5 w-3.5" />}
              <span>PDF</span>
            </button>
            <button
              type="button"
              disabled={!report || Boolean(exporting)}
              onClick={() => handleExport('EXCEL', 'xlsx')}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-3.5 py-2 text-xs font-semibold text-primary transition hover:bg-emerald-100 disabled:opacity-50 cursor-pointer"
            >
              {exporting === 'EXCEL' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileSpreadsheet className="h-3.5 w-3.5" />}
              <span>Excel (.xlsx)</span>
            </button>
            <button
              type="button"
              disabled={!report || Boolean(exporting)}
              onClick={() => handleExport('CSV', 'csv')}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-xs font-semibold text-dark transition hover:bg-gray-50 disabled:opacity-50 cursor-pointer"
            >
              {exporting === 'CSV' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Download className="h-3.5 w-3.5" />}
              <span>CSV</span>
            </button>
            <button
              type="button"
              disabled={!report}
              onClick={handlePrint}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-xs font-semibold text-dark transition hover:bg-gray-50 disabled:opacity-50 cursor-pointer"
            >
              <Printer className="h-3.5 w-3.5 text-primary" />
              <span>Print Report</span>
            </button>
          </div>
        </div>

        {/* Date Preset & Filter Controls */}
        <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4 print:hidden">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-muted">
              <Calendar className="h-3.5 w-3.5 text-primary" /> Date Range
            </span>
            <button
              type="button"
              onClick={handleResetFilters}
              className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline cursor-pointer"
            >
              <RotateCcw className="h-3 w-3" /> Reset Filters
            </button>
          </div>

          <div className="flex flex-wrap gap-2">
            {DATE_PRESETS.map((preset) => (
              <button
                key={preset.value}
                type="button"
                onClick={() => setDatePreset(preset.value)}
                className={`min-h-[36px] rounded-xl px-3 py-1.5 text-xs font-semibold border transition cursor-pointer ${
                  datePreset === preset.value
                    ? 'border-primary bg-primary text-white shadow-xs'
                    : 'border-gray-200 bg-surface text-dark hover:border-emerald-300 hover:bg-mint-bg'
                }`}
              >
                {preset.label}
              </button>
            ))}
          </div>

          {datePreset === 'CUSTOM' && (
            <div className="grid grid-cols-1 gap-3 rounded-xl border border-emerald-100 bg-mint-bg/50 p-3 sm:grid-cols-3 sm:items-end">
              <div>
                <label htmlFor="report-from-date" className="block text-xs font-semibold text-dark mb-1">
                  From Date
                </label>
                <input
                  id="report-from-date"
                  type="date"
                  value={fromDate}
                  onChange={(e) => setFromDate(e.target.value)}
                  className="w-full min-h-[38px] rounded-xl border border-gray-200 bg-white px-3 py-1.5 text-xs"
                />
              </div>
              <div>
                <label htmlFor="report-to-date" className="block text-xs font-semibold text-dark mb-1">
                  To Date
                </label>
                <input
                  id="report-to-date"
                  type="date"
                  value={toDate}
                  onChange={(e) => setToDate(e.target.value)}
                  className="w-full min-h-[38px] rounded-xl border border-gray-200 bg-white px-3 py-1.5 text-xs"
                />
              </div>
              <button
                type="button"
                onClick={() => loadReport()}
                className="min-h-[38px] rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark cursor-pointer"
              >
                Apply Date Range
              </button>
            </div>
          )}

          <div className="grid grid-cols-1 gap-3 pt-1 sm:grid-cols-3">
            <div>
              <label htmlFor="filter-delivery-status" className="mb-1 flex items-center gap-1 text-xs font-semibold text-muted">
                <Filter className="h-3 w-3 text-primary" /> Delivery Status
              </label>
              <select
                id="filter-delivery-status"
                value={deliveryStatus}
                onChange={(e) => setDeliveryStatus(e.target.value)}
                className="w-full min-h-[40px] rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs text-dark focus:border-primary focus:outline-none"
              >
                {DELIVERY_STATUS_OPTIONS.map((opt) => (
                  <option key={opt.value || 'ALL'} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="filter-payment-method" className="mb-1 flex items-center gap-1 text-xs font-semibold text-muted">
                <IndianRupee className="h-3 w-3 text-primary" /> Payment Method
              </label>
              <select
                id="filter-payment-method"
                value={paymentMethod}
                onChange={(e) => setPaymentMethod(e.target.value)}
                className="w-full min-h-[40px] rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs text-dark focus:border-primary focus:outline-none"
              >
                {PAYMENT_METHOD_OPTIONS.map((opt) => (
                  <option key={opt.value || 'ALL'} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="filter-cod-settlement" className="mb-1 flex items-center gap-1 text-xs font-semibold text-muted">
                <Banknote className="h-3 w-3 text-primary" /> COD Settlement Status
              </label>
              <select
                id="filter-cod-settlement"
                value={codSettlementStatus}
                onChange={(e) => setCodSettlementStatus(e.target.value)}
                className="w-full min-h-[40px] rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs text-dark focus:border-primary focus:outline-none"
              >
                {COD_SETTLEMENT_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-xs font-medium text-primary print:hidden">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={() => loadReport()} />}

        {loading ? (
          <LoadingSpinner label="Generating live delivery & COD reconciliation report..." />
        ) : !report ? (
          <EmptyState
            icon={FileSpreadsheet}
            title="Select a delivery partner to inspect reports"
            description="Choose an approved delivery partner to view their assigned order history and COD settlement records."
          />
        ) : (
          <div className="space-y-6">
            {/* Branded Report Document Header (visible on screen & Print) */}
            <div className="rounded-2xl border border-emerald-200 bg-white p-5 shadow-xs">
              <div className="flex flex-col justify-between gap-4 border-b border-emerald-100 pb-4 sm:flex-row sm:items-center">
                <div className="flex items-center gap-3">
                  {/* FreshBulk SVG Business Logo */}
                  <svg
                    xmlns="http://www.w3.org/2000/svg"
                    viewBox="0 0 64 64"
                    fill="none"
                    className="h-12 w-12 shrink-0 rounded-xl shadow-xs"
                    aria-label="Arun Wholesale Mandi Logo"
                  >
                    <rect width="64" height="64" rx="16" fill="#166534" />
                    <path d="M46 18C32 18 20 26 18 42C34 40 44 30 46 18Z" fill="#22C55E" />
                    <path d="M18 46C22 36 30 28 42 22" stroke="#F0FDF4" strokeWidth="3" strokeLinecap="round" />
                  </svg>
                  <div>
                    <h3 className="font-display text-lg font-bold text-primary">
                      {report.businessName || 'Arun Wholesale Mandi'}
                    </h3>
                    <p className="text-xs text-muted">
                      {report.brandTagline || 'FreshBulk – Fresh Vegetables. Better Prices.'}
                    </p>
                  </div>
                </div>
                <div className="text-left sm:text-right">
                  <p className="font-mono text-xs font-bold text-primary">Report ID: {report.reportId}</p>
                  <p className="text-xs text-muted">Generated: {formatDateTime(report.generatedAt)}</p>
                </div>
              </div>

              <div className="mt-4 grid grid-cols-1 gap-3 rounded-xl bg-mint-bg/60 p-3.5 text-xs sm:grid-cols-2 lg:grid-cols-4">
                <div>
                  <span className="block text-[11px] font-semibold uppercase text-muted">Delivery Partner</span>
                  <span className="font-bold text-dark">{report.deliveryPartnerName}</span>
                </div>
                <div>
                  <span className="block text-[11px] font-semibold uppercase text-muted">Partner ID &amp; Vehicle</span>
                  <span className="font-semibold text-dark">
                    {report.deliveryPartnerCode} (#{report.deliveryPartnerId}) · {report.vehicleInfo}
                  </span>
                </div>
                <div>
                  <span className="block text-[11px] font-semibold uppercase text-muted">Selected Date Range</span>
                  <span className="font-semibold text-dark">{report.selectedDateRangeLabel}</span>
                </div>
                <div>
                  <span className="block text-[11px] font-semibold uppercase text-muted">Applied Filters</span>
                  <span className="font-medium text-dark">{report.appliedFiltersSummary}</span>
                </div>
              </div>
            </div>

            {/* 7 Summary Cards */}
            {summary && (
              <>
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                  <StatCard
                    title="Total Orders"
                    value={summary.totalOrders}
                    subtitle={`COD: ${summary.codOrderCount} · Online: ${summary.onlinePaidOrderCount}`}
                    icon={ClipboardList}
                  />
                  <StatCard
                    title="Delivered Orders"
                    value={summary.deliveredOrders}
                    subtitle={`Active/Other: ${summary.activeOrOtherOrders}`}
                    icon={CheckCircle2}
                  />
                  <StatCard
                    title="Cancelled Orders"
                    value={summary.cancelledOrders}
                    subtitle="Assigned cancelled shipments"
                    icon={XCircle}
                    tone={summary.cancelledOrders > 0 ? 'red' : 'green'}
                  />
                  <StatCard
                    title="Total Order Value"
                    value={formatCurrency(summary.totalOrderValue)}
                    subtitle={`Online Paid: ${formatCurrency(summary.onlinePaidOrderValue)}`}
                    icon={IndianRupee}
                  />
                  <StatCard
                    title="Total COD Collected"
                    value={formatCurrency(summary.totalCodCollected)}
                    subtitle={`COD Orders Value: ${formatCurrency(summary.codOrderValue)}`}
                    icon={Banknote}
                  />
                  <StatCard
                    title="Total Settled Amount"
                    value={formatCurrency(summary.totalSettledAmount)}
                    subtitle="Verified mandi cash handovers"
                    icon={ShieldCheck}
                  />
                  <StatCard
                    title="Pending Settlement Amount"
                    value={formatCurrency(summary.pendingSettlementAmount)}
                    subtitle="Collected cash awaiting handover"
                    icon={Truck}
                    tone={Number(summary.pendingSettlementAmount || 0) > 0 ? 'amber' : 'green'}
                  />
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-emerald-100 bg-mint-bg px-4 py-2.5 text-xs text-primary">
                  <span>
                    <strong>Cash Separation Guard:</strong> Online-paid orders ({summary.onlinePaidOrderCount} ·{' '}
                    {formatCurrency(summary.onlinePaidOrderValue)}) and Credit orders ({summary.creditOrderCount} ·{' '}
                    {formatCurrency(summary.creditOrderValue)}) are tracked separately and excluded from COD cash totals.
                  </span>
                </div>
              </>
            )}

            {/* Individual Order Details */}
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-display text-base font-bold text-dark">
                  Assigned Order &amp; COD Breakdown ({orders.length})
                </h3>
                <span className="text-xs text-muted">
                  Sensitive customer PII, KYC documents &amp; payment credentials excluded
                </span>
              </div>

              {orders.length === 0 ? (
                <EmptyState
                  icon={Truck}
                  title="No assigned orders match your filters"
                  description="Try selecting All Time or clearing delivery/payment filters to inspect complete history."
                />
              ) : (
                <>
                  {/* Desktop & Print Table */}
                  <div className="hidden overflow-x-auto md:block print:block">
                    <table className="min-w-full divide-y divide-gray-200 text-xs">
                      <thead className="bg-emerald-50/80 text-left font-semibold uppercase text-emerald-950">
                        <tr>
                          <th className="px-3 py-2.5">Order ID</th>
                          <th className="px-3 py-2.5">Order Date</th>
                          <th className="px-3 py-2.5">Customer</th>
                          <th className="px-3 py-2.5">Products &amp; Quantities</th>
                          <th className="px-3 py-2.5 text-right">Order Amt</th>
                          <th className="px-3 py-2.5">Payment</th>
                          <th className="px-3 py-2.5 text-right">COD Collected</th>
                          <th className="px-3 py-2.5 text-right">Settled Amt</th>
                          <th className="px-3 py-2.5 text-right">Pending COD</th>
                          <th className="px-3 py-2.5">Delivery Status</th>
                          <th className="px-3 py-2.5">Completed / Settle Ref</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-gray-100">
                        {orders.map((o) => (
                          <tr key={o.deliveryId || o.orderId} className="hover:bg-surface/80">
                            <td className="px-3 py-2.5 whitespace-nowrap">
                              <p className="font-mono font-bold text-primary">{o.orderNumber}</p>
                              <p className="text-[11px] text-muted">ID #{o.orderId}</p>
                            </td>
                            <td className="px-3 py-2.5 whitespace-nowrap text-muted">{formatDateTime(o.orderDate)}</td>
                            <td className="px-3 py-2.5 font-medium text-dark">{o.customerName}</td>
                            <td className="px-3 py-2.5 max-w-[230px]">
                              <p className="font-medium text-dark">{o.productNames}</p>
                              <p className="text-[11px] text-muted">Qty: {o.quantitiesSummary}</p>
                            </td>
                            <td className="px-3 py-2.5 text-right font-semibold text-dark whitespace-nowrap">
                              {formatCurrency(o.orderAmount)}
                            </td>
                            <td className="px-3 py-2.5 whitespace-nowrap">
                              <span
                                className={`inline-flex rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                                  o.codOrder
                                    ? 'bg-amber-50 text-amber-800'
                                    : 'bg-emerald-50 text-primary'
                                }`}
                              >
                                {o.paymentMethod}
                              </span>
                            </td>
                            <td className="px-3 py-2.5 text-right font-semibold whitespace-nowrap">
                              {o.codOrder ? formatCurrency(o.collectedCodAmount) : <span className="text-muted">Online/NA</span>}
                            </td>
                            <td className="px-3 py-2.5 text-right font-semibold text-primary whitespace-nowrap">
                              {o.codOrder ? formatCurrency(o.settledAmount) : <span className="text-muted">—</span>}
                            </td>
                            <td className="px-3 py-2.5 text-right font-semibold whitespace-nowrap">
                              {o.codOrder ? (
                                <span className={Number(o.pendingSettlementAmount) > 0 ? 'text-amber-700' : 'text-dark'}>
                                  {formatCurrency(o.pendingSettlementAmount)}
                                </span>
                              ) : (
                                <span className="text-muted">—</span>
                              )}
                            </td>
                            <td className="px-3 py-2.5">
                              <OrderStatusBadge status={o.deliveryStatus} />
                            </td>
                            <td className="px-3 py-2.5 whitespace-nowrap text-muted">
                              <p>{o.deliveryCompletionDate ? formatDateTime(o.deliveryCompletionDate) : '—'}</p>
                              {o.settlementReference && (
                                <p className="font-mono text-[11px] text-primary">
                                  Ref: {o.settlementReference} ({o.settlementDate})
                                </p>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  {/* Mobile Responsive Card View */}
                  <div className="space-y-3 md:hidden print:hidden">
                    {orders.map((o) => (
                      <div key={o.deliveryId || o.orderId} className="rounded-xl border border-gray-200 p-4 space-y-2.5 text-xs">
                        <div className="flex items-start justify-between gap-2">
                          <div>
                            <p className="font-mono font-bold text-primary">{o.orderNumber}</p>
                            <p className="text-[11px] text-muted">Order #{o.orderId} · {formatDateTime(o.orderDate)}</p>
                          </div>
                          <OrderStatusBadge status={o.deliveryStatus} />
                        </div>
                        <p className="font-semibold text-dark">{o.customerName}</p>
                        <p className="text-dark">{o.productNames}</p>
                        <p className="text-muted">Quantities: {o.quantitiesSummary}</p>
                        <div className="grid grid-cols-2 gap-2 rounded-lg bg-surface p-2.5">
                          <div>
                            <span className="text-muted">Order Value:</span>{' '}
                            <strong className="text-dark">{formatCurrency(o.orderAmount)}</strong>
                          </div>
                          <div>
                            <span className="text-muted">Payment:</span>{' '}
                            <strong className="text-dark">{o.paymentMethod}</strong>
                          </div>
                          {o.codOrder && (
                            <>
                              <div>
                                <span className="text-muted">COD Collected:</span>{' '}
                                <strong>{formatCurrency(o.collectedCodAmount)}</strong>
                              </div>
                              <div>
                                <span className="text-muted">Settled:</span>{' '}
                                <strong className="text-primary">{formatCurrency(o.settledAmount)}</strong>
                              </div>
                              <div>
                                <span className="text-muted">Pending:</span>{' '}
                                <strong className="text-amber-700">{formatCurrency(o.pendingSettlementAmount)}</strong>
                              </div>
                            </>
                          )}
                          <div>
                            <span className="text-muted">Completed:</span>{' '}
                            <span>{o.deliveryCompletionDate ? formatDateTime(o.deliveryCompletionDate) : '—'}</span>
                          </div>
                        </div>
                        {o.settlementReference && (
                          <p className="font-mono text-[11px] text-primary">
                            Settlement Ref: {o.settlementReference} ({o.settlementDate})
                          </p>
                        )}
                      </div>
                    ))}
                  </div>
                </>
              )}
            </div>

            {/* COD Settlement History */}
            <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-4">
              <div className="flex items-center gap-2">
                <History className="h-4 w-4 text-primary" />
                <h3 className="font-display text-base font-bold text-dark">
                  COD Settlement History &amp; Handover Evidence ({settlements.length})
                </h3>
              </div>
              {settlements.length === 0 ? (
                <p className="text-xs text-muted">No COD batch settlements found for the selected filter period.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-gray-200 text-xs">
                    <thead className="bg-surface text-left font-semibold uppercase text-muted">
                      <tr>
                        <th className="px-3 py-2.5">Settlement Ref</th>
                        <th className="px-3 py-2.5">Settlement Date</th>
                        <th className="px-3 py-2.5">Method</th>
                        <th className="px-3 py-2.5">External Ref</th>
                        <th className="px-3 py-2.5">Linked Orders</th>
                        <th className="px-3 py-2.5 text-right">Collected</th>
                        <th className="px-3 py-2.5 text-right">Settled</th>
                        <th className="px-3 py-2.5">Status</th>
                        <th className="px-3 py-2.5">Verified By / Notes</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                      {settlements.map((s) => (
                        <tr key={s.settlementId}>
                          <td className="px-3 py-2.5 font-mono font-bold text-primary whitespace-nowrap">
                            {s.settlementReference}
                          </td>
                          <td className="px-3 py-2.5 whitespace-nowrap">{s.settlementDate}</td>
                          <td className="px-3 py-2.5">{s.settlementMethod}</td>
                          <td className="px-3 py-2.5 text-muted">{s.settlementReferenceExternal || '—'}</td>
                          <td className="px-3 py-2.5 font-mono text-[11px]">{(s.orderNumbers || []).join(', ') || '—'}</td>
                          <td className="px-3 py-2.5 text-right font-medium">{formatCurrency(s.totalCollectedAmount)}</td>
                          <td className="px-3 py-2.5 text-right font-bold text-primary">{formatCurrency(s.settledAmount)}</td>
                          <td className="px-3 py-2.5">
                            <OrderStatusBadge status={s.status} />
                          </td>
                          <td className="px-3 py-2.5 text-muted">
                            <span>{s.verifiedByName || 'Admin'}</span>
                            {(s.reversalReason || s.notes) && (
                              <p className="text-[11px] text-amber-800">{s.reversalReason || s.notes}</p>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {/* Bottom Financial Reconciliation Summary */}
            {summary && (
              <div className="rounded-2xl border border-emerald-200 bg-mint-bg p-5 shadow-xs space-y-3">
                <h3 className="font-display text-base font-bold text-primary">
                  Financial Summary &amp; Reconciliation
                </h3>
                <div className="grid grid-cols-1 gap-3 text-xs sm:grid-cols-2 lg:grid-cols-4">
                  <div className="rounded-xl bg-white p-3 border border-emerald-100">
                    <span className="text-muted block">Total Assigned Order Value</span>
                    <span className="text-base font-bold text-dark">{formatCurrency(summary.totalOrderValue)}</span>
                  </div>
                  <div className="rounded-xl bg-white p-3 border border-emerald-100">
                    <span className="text-muted block">Online-Paid + Credit (Non-COD)</span>
                    <span className="text-base font-bold text-dark">
                      {formatCurrency(Number(summary.onlinePaidOrderValue || 0) + Number(summary.creditOrderValue || 0))}
                    </span>
                  </div>
                  <div className="rounded-xl bg-white p-3 border border-emerald-100">
                    <span className="text-muted block">Total COD Collected</span>
                    <span className="text-base font-bold text-primary">{formatCurrency(summary.totalCodCollected)}</span>
                  </div>
                  <div className="rounded-xl bg-white p-3 border border-emerald-100">
                    <span className="text-muted block">Settled / Pending COD</span>
                    <span className="text-base font-bold text-dark">
                      {formatCurrency(summary.totalSettledAmount)} /{' '}
                      <span className={Number(summary.pendingSettlementAmount) > 0 ? 'text-amber-700' : 'text-primary'}>
                        {formatCurrency(summary.pendingSettlementAmount)}
                      </span>
                    </span>
                  </div>
                </div>
              </div>
            )}

            {/* Admin Audit Log Review */}
            {adminMode && (
              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs space-y-3 print:hidden">
                <div className="flex items-center justify-between">
                  <h3 className="font-display text-base font-bold text-dark">
                    Report Export Audit Trail ({auditLogs.length})
                  </h3>
                  <button
                    type="button"
                    onClick={() => setShowAuditLogs((p) => !p)}
                    className="text-xs font-semibold text-primary hover:underline cursor-pointer"
                  >
                    {showAuditLogs ? 'Hide Audit Trail' : 'Show Audit Trail'}
                  </button>
                </div>
                {showAuditLogs && (
                  auditLogs.length === 0 ? (
                    <p className="text-xs text-muted">No report exports logged yet for this partner.</p>
                  ) : (
                    <div className="overflow-x-auto">
                      <table className="min-w-full divide-y divide-gray-200 text-xs">
                        <thead className="bg-surface text-left font-semibold uppercase text-muted">
                          <tr>
                            <th className="px-3 py-2">Timestamp</th>
                            <th className="px-3 py-2">Actor</th>
                            <th className="px-3 py-2">Role</th>
                            <th className="px-3 py-2">Action</th>
                            <th className="px-3 py-2">Details</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-gray-100">
                          {auditLogs.map((log) => (
                            <tr key={log.id}>
                              <td className="px-3 py-2 whitespace-nowrap text-muted">{formatDateTime(log.createdAt)}</td>
                              <td className="px-3 py-2 font-semibold text-dark">{log.actorName}</td>
                              <td className="px-3 py-2">{log.actorRole}</td>
                              <td className="px-3 py-2 font-mono text-primary">{log.action}</td>
                              <td className="px-3 py-2 text-muted">{log.reason}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
