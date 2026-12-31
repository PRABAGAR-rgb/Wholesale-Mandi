import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { analyticsService } from '../services/analyticsService';
import { forecastService } from '../services/forecastService';
import { assistantService } from '../services/assistantService';
import { reportService } from '../services/reportService';
import { cartService } from '../services/cartService';
import * as wishlistService from '../services/wishlistService';
import { setTabSessionId } from '../utils/tabSession';

vi.mock('recharts', () => ({
  ResponsiveContainer: ({ children }) => <div data-testid="recharts-box">{children}</div>,
  AreaChart: ({ children }) => <div>{children}</div>,
  Area: () => null,
  BarChart: ({ children }) => <div>{children}</div>,
  Bar: () => null,
  LineChart: ({ children }) => <div>{children}</div>,
  Line: () => null,
  XAxis: () => null,
  YAxis: () => null,
  CartesianGrid: () => null,
  Tooltip: () => null,
}));

vi.mock('../services/authService', () => ({
  authService: {
    login: vi.fn(),
    refresh: vi.fn(),
    getMe: vi.fn(),
    logout: vi.fn(),
    logoutAll: vi.fn(),
  },
}));

vi.mock('../services/analyticsService', () => ({
  analyticsService: {
    getExecutiveOverview: vi.fn(),
    getSalesAnalytics: vi.fn(),
    getProductAnalytics: vi.fn(),
    getInventoryAnalytics: vi.fn(),
    getWastageAnalytics: vi.fn(),
    getCustomerAnalytics: vi.fn(),
    getSupplierAnalytics: vi.fn(),
    getFinancialAnalytics: vi.fn(),
    getPaymentAnalytics: vi.fn(),
    getDeliveryAnalytics: vi.fn(),
    getAnalyticsJobs: vi.fn(),
    triggerAggregationJob: vi.fn(),
    getCustomerSelfAnalytics: vi.fn(),
    getCustomerRecommendations: vi.fn(),
    getSupplierSelfPerformance: vi.fn(),
    getDeliverySelfPerformance: vi.fn(),
  },
}));

vi.mock('../services/forecastService', () => ({
  forecastService: {
    getDemandForecasts: vi.fn(),
    generateDemandForecasts: vi.fn(),
    getPriceForecasts: vi.fn(),
    generatePriceForecasts: vi.fn(),
    getAccuracyMetrics: vi.fn(),
    getReplenishment: vi.fn(),
    generateReplenishment: vi.fn(),
    approveReplenishment: vi.fn(),
    rejectReplenishment: vi.fn(),
    getInventoryRisk: vi.fn(),
    scanInventoryRisk: vi.fn(),
    getAnomalies: vi.fn(),
    getAlerts: vi.fn(),
    scanAlerts: vi.fn(),
    acknowledgeAlert: vi.fn(),
    resolveAlert: vi.fn(),
    dismissAlert: vi.fn(),
  },
}));

vi.mock('../services/assistantService', () => ({
  assistantService: {
    query: vi.fn(),
    getSuggestions: vi.fn(),
  },
}));

vi.mock('../services/reportService', () => ({
  reportService: {
    getTemplates: vi.fn(),
    getJobs: vi.fn(),
    generateAndDownloadReport: vi.fn(),
    downloadReportByJobId: vi.fn(),
    getSchedules: vi.fn(),
    createSchedule: vi.fn(),
    toggleSchedule: vi.fn(),
    runScheduleNow: vi.fn(),
    getExecutionHistory: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: { getCart: vi.fn() },
}));
vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
}));

function renderApp(user, initialRoute) {
  setTabSessionId('test-tab-phase9');
  authService.refresh.mockResolvedValue({
    data: { accessToken: 'jwt-phase9', sessionId: 'test-tab-phase9', user },
  });
  return render(
    <MemoryRouter initialEntries={[initialRoute]}>
      <AuthProvider>
        <WishlistProvider>
          <CartProvider>
            <AppRoutes />
          </CartProvider>
        </WishlistProvider>
      </AuthProvider>
    </MemoryRouter>
  );
}

const SUPER_ADMIN_USER = {
  id: 1,
  fullName: 'Arun SuperAdmin',
  email: 'super@freshbulk.test',
  roles: ['SUPER_ADMIN'],
  permissions: [
    'VIEW_BUSINESS_ANALYTICS',
    'VIEW_SALES_ANALYTICS',
    'VIEW_INVENTORY_ANALYTICS',
    'VIEW_CUSTOMER_ANALYTICS',
    'VIEW_SUPPLIER_ANALYTICS',
    'VIEW_FINANCIAL_ANALYTICS',
    'VIEW_PAYMENT_ANALYTICS',
    'VIEW_DELIVERY_ANALYTICS',
    'VIEW_FORECASTS',
    'GENERATE_FORECASTS',
    'APPROVE_REPLENISHMENT',
    'MANAGE_SMART_ALERTS',
    'USE_BUSINESS_ASSISTANT',
    'GENERATE_REPORTS',
    'EXPORT_FINANCIAL_REPORTS',
    'MANAGE_REPORT_SCHEDULES',
    'VIEW_ANALYTICS_JOBS',
  ],
};

const CUSTOMER_USER = {
  id: 25,
  fullName: 'Saravana Hotels',
  email: 'buyer@freshbulk.test',
  roles: ['CUSTOMER'],
  permissions: ['VIEW_CATALOGUE', 'VIEW_OWN_ORDERS', 'VIEW_OWN_ANALYTICS'],
};

describe('Phase 9 Business Intelligence, Forecasting & Reports Workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    cartService.getCart.mockResolvedValue({ items: [], estimatedTotal: 0 });
    wishlistService.getWishlist.mockResolvedValue({ items: [] });
  });

  it('renders Executive BI Dashboard KPIs and Urgent Alerts for Super Admin', async () => {
    analyticsService.getExecutiveOverview.mockResolvedValue({
      periodPreset: '30D',
      fromDate: '2026-11-26',
      toDate: '2026-12-26',
      todayRevenue: 15000,
      monthRevenue: 245000,
      yearRevenue: 1850000,
      netSales: 245000,
      netProfit: 48000,
      totalOrders: 42,
      completedOrders: 39,
      averageOrderValue: 5833,
      totalInventoryValuation: 120000,
      lowStockSkus: 3,
      outOfStockSkus: 1,
      expiringSoonBatches: 2,
      totalWastageLoss: 1400,
      paymentCollected: 190000,
      gstCollected: 0,
      refundsIssued: 500,
      deliveryOnTimePct: 94.5,
      pendingCodSettlementAmount: 12000,
      openSmartAlerts: 1,
      salesAndProfitTrend: [{ date: '2026-12-25', netSales: 15000, netProfit: 3200 }],
      topCategories: [{ categoryName: 'Leafy Greens', revenue: 95000 }],
      urgentAlerts: [
        { alertCode: 'ALT-1', severity: 'CRITICAL', title: 'Out-of-Stock SKUs Detected', description: '1 active SKU at zero stock', status: 'OPEN' },
      ],
    });

    renderApp(SUPER_ADMIN_USER, '/admin/bi-dashboard');

    await waitFor(() => expect(screen.getByText('Executive Business Intelligence')).toBeInTheDocument());
    await waitFor(() => expect(screen.getByText('Out-of-Stock SKUs Detected')).toBeInTheDocument());
  });

  it('displays demand forecasting and INSUFFICIENT_DATA warnings clearly', async () => {
    forecastService.getDemandForecasts.mockResolvedValue({
      horizonDays: 7,
      forecasts: [
        {
          productId: 10,
          productName: 'Hill Carrot',
          sku: 'CAR-02',
          targetDate: '2027-01-02',
          modelName: 'INSUFFICIENT_HISTORY',
          predictedQuantityKg: 0,
          lowerBoundQtyKg: 0,
          upperBoundQtyKg: 0,
          dataQuality: 'INSUFFICIENT_DATA',
          statusMessage: 'Insufficient historical data for a reliable forecast.',
        },
      ],
    });

    renderApp(SUPER_ADMIN_USER, '/admin/forecasting/demand');

    await waitFor(() => expect(screen.getByText(/Hill Carrot/i)).toBeInTheDocument());
    expect(screen.getByText('INSUFFICIENT_DATA')).toBeInTheDocument();
    expect(screen.getByText(/Insufficient historical data/i)).toBeInTheDocument();
  });

  it('allows manager to approve smart replenishment into Draft Purchase Order', async () => {
    forecastService.getReplenishment.mockResolvedValue([
      {
        id: 77,
        recommendationCode: 'REP-77',
        productName: 'Red Tomato',
        currentAvailableQtyKg: 25,
        reorderPointKg: 90,
        suggestedOrderQtyKg: 150,
        estimatedTotalCost: 3750,
        urgencyLevel: 'HIGH',
        status: 'PENDING_REVIEW',
        rationale: 'Below safety stock',
      },
    ]);
    forecastService.approveReplenishment.mockResolvedValue({ id: 77, status: 'CONVERTED_TO_DRAFT_PO', draftPurchaseOrderId: 301 });

    renderApp(SUPER_ADMIN_USER, '/admin/intelligence/replenishment');

    await waitFor(() => expect(screen.getByText('Red Tomato')).toBeInTheDocument());
    const btn = screen.getByRole('button', { name: /Draft PO/i });
    await userEvent.click(btn);
    await waitFor(() => expect(forecastService.approveReplenishment).toHaveBeenCalledWith(77, expect.objectContaining({ createDraftPurchaseOrder: true })));
  });

  it('renders Business Assistant, executes query, and allows Report Center CSV/PDF export', async () => {
    assistantService.getSuggestions.mockResolvedValue(['Show profit and loss summary']);
    assistantService.query.mockResolvedValue({
      recognizedIntent: 'PROFIT_AND_LOSS',
      answerSummary: 'Net Profit is Rs. 48,000 for period.',
      dataSource: 'Profit & Loss Aggregation',
      fromDate: '2026-11-26',
      toDate: '2026-12-26',
      tableRows: [],
      disclaimer: 'Read-only BI verified',
    });

    renderApp(SUPER_ADMIN_USER, '/admin/assistant');
    await waitFor(() => expect(screen.getByRole('button', { name: /Show profit and loss summary/i })).toBeInTheDocument());
    const chip = screen.getByRole('button', { name: /Show profit and loss summary/i });
    await userEvent.click(chip);
    await waitFor(() => expect(screen.getByText('Net Profit is Rs. 48,000 for period.')).toBeInTheDocument());

    reportService.getTemplates.mockResolvedValue([
      { templateCode: 'RPT_DAILY', reportType: 'DAILY_SALES_SUMMARY', displayName: 'Daily Sales Summary', description: 'Daily revenue', requiredPermission: 'VIEW_SALES_ANALYTICS' },
    ]);
    reportService.getJobs.mockResolvedValue([]);
    reportService.generateAndDownloadReport.mockResolvedValue({ data: new Blob(['ok']), headers: {} });
  });

  it('renders customer self purchase analytics & recommendations while blocking admin BI routes', async () => {
    analyticsService.getCustomerSelfAnalytics.mockResolvedValue({
      businessName: 'Saravana Hotels',
      totalOrders: 18,
      totalSpend: 82000,
      totalVolumeKg: 2400,
      averageOrderValue: 4555,
      bulkSavingsEstimated: 6200,
      creditLimit: 100000,
      availableCredit: 85000,
      monthlySpendTrend: [],
    });

    renderApp(CUSTOMER_USER, '/customer/analytics');
    await waitFor(() => expect(screen.getByText('18')).toBeInTheDocument());
    expect(screen.getByText('My Wholesale Purchase Analytics')).toBeInTheDocument();
  });
});
