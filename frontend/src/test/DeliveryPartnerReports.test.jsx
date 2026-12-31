import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { deliveryOpsService } from '../services/deliveryOpsService';
import { userService } from '../services/userService';
import { cartService } from '../services/cartService';
import * as wishlistService from '../services/wishlistService';
import { setTabSessionId } from '../utils/tabSession';

vi.mock('../services/authService', () => ({
  authService: {
    login: vi.fn(),
    refresh: vi.fn(),
    getMe: vi.fn(),
    logout: vi.fn(),
    logoutAll: vi.fn(),
  },
}));

vi.mock('../services/userService', () => ({
  userService: {
    getUnreadNotificationCount: vi.fn(),
    getNotifications: vi.fn(),
    markNotificationRead: vi.fn(),
    markAllNotificationsRead: vi.fn(),
    getDeliveryDashboard: vi.fn(),
  },
}));

vi.mock('../services/deliveryOpsService', () => ({
  deliveryOpsService: {
    getMyPartnerProfile: vi.fn(),
    getMyDeliveries: vi.fn(),
    getMyCodCollections: vi.fn(),
    getMyCodSettlements: vi.fn(),
    getMyDeliveryReport: vi.fn(),
    exportMyDeliveryReport: vi.fn(),
    recordMyPrintAudit: vi.fn(),
    getPartners: vi.fn(),
    getAdminDeliveryPartnerReport: vi.fn(),
    exportAdminDeliveryPartnerReport: vi.fn(),
    getDeliveryReportAuditLogs: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: { getCart: vi.fn() },
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
}));

const PARTNER_USER = {
  id: 30,
  fullName: 'Ramesh Kumar',
  email: 'ramesh@freshbulk.test',
  roles: ['DELIVERY_PARTNER'],
  permissions: [
    'UPDATE_ASSIGNED_DELIVERY',
    'SUBMIT_DELIVERY_LOCATION',
    'VERIFY_DELIVERY_OTP',
    'RECORD_COD_COLLECTION',
    'VIEW_OWN_ANALYTICS',
    'MANAGE_OWN_PROFILE',
  ],
};

const ADMIN_USER = {
  id: 2,
  fullName: 'Mandi Admin',
  email: 'admin@freshbulk.test',
  roles: ['ADMIN'],
  permissions: ['VIEW_DELIVERY_REPORTS', 'ASSIGN_DELIVERIES', 'MANAGE_DELIVERY_PARTNERS'],
};

const CUSTOMER_USER = {
  id: 10,
  fullName: 'Hotel Buyer',
  email: 'buyer@freshbulk.test',
  roles: ['CUSTOMER'],
  permissions: ['VIEW_CATALOGUE', 'VIEW_OWN_ORDERS'],
};

const MOCK_REPORT = {
  reportId: 'AWM-DRPT-20261231-000001',
  businessName: 'Arun Wholesale Mandi',
  brandTagline: 'FreshBulk - Fresh Vegetables. Better Prices.',
  deliveryPartnerId: 7,
  deliveryPartnerCode: 'DP-00007',
  deliveryPartnerName: 'Ramesh Kumar',
  vehicleInfo: 'Mini Tempo (TN09AB1234)',
  selectedDatePreset: 'ALL_TIME',
  selectedDateRangeLabel: 'All Time (Complete History)',
  appliedFiltersSummary: 'Status: ALL | Payment: ALL | COD Settlement: ALL',
  generatedAt: '2026-12-31T10:00:00Z',
  timezone: 'Asia/Kolkata',
  summary: {
    totalOrders: 3,
    deliveredOrders: 2,
    cancelledOrders: 1,
    activeOrOtherOrders: 0,
    totalOrderValue: 4550,
    onlinePaidOrderCount: 1,
    onlinePaidOrderValue: 2500,
    creditOrderCount: 0,
    creditOrderValue: 0,
    codOrderCount: 2,
    codOrderValue: 2050,
    totalCodCollected: 2050,
    totalSettledAmount: 1200,
    pendingSettlementAmount: 850,
  },
  orders: [
    {
      deliveryId: 101,
      orderId: 501,
      orderNumber: 'AWM-ORD-501',
      trackingNumber: 'AWM-TRK-501',
      orderDate: '2026-12-30T08:00:00Z',
      customerName: 'Hotel Spice Palace',
      productNames: 'Country Tomato',
      quantitiesSummary: '30 KG',
      orderAmount: 1200,
      paymentMethod: 'CASH_ON_DELIVERY',
      codOrder: true,
      collectedCodAmount: 1200,
      settledAmount: 1200,
      pendingSettlementAmount: 0,
      codSettlementStatus: 'SETTLED',
      settlementReference: 'AWM-CODS-20261230-000001',
      settlementDate: '2026-12-30',
      deliveryStatus: 'DELIVERED',
      deliveryCompletionDate: '2026-12-30T10:00:00Z',
    },
    {
      deliveryId: 102,
      orderId: 502,
      orderNumber: 'AWM-ORD-502',
      trackingNumber: 'AWM-TRK-502',
      orderDate: '2026-12-31T06:30:00Z',
      customerName: 'Green Supermart',
      productNames: 'Bellary Onion',
      quantitiesSummary: '50 KG',
      orderAmount: 2500,
      paymentMethod: 'RAZORPAY_ONLINE',
      codOrder: false,
      collectedCodAmount: 0,
      settledAmount: 0,
      pendingSettlementAmount: 0,
      codSettlementStatus: 'NON_COD',
      deliveryStatus: 'DELIVERED',
      deliveryCompletionDate: '2026-12-31T08:30:00Z',
    },
  ],
  settlements: [
    {
      settlementId: 1,
      settlementReference: 'AWM-CODS-20261230-000001',
      settlementDate: '2026-12-30',
      settlementMethod: 'CASH',
      totalCollectedAmount: 1200,
      settledAmount: 1200,
      status: 'SETTLED',
      verifiedByName: 'Mandi Admin',
      orderNumbers: ['AWM-ORD-501'],
    },
  ],
};

function renderWithRoute(user, route) {
  setTabSessionId('tab-delivery-reports');
  authService.refresh.mockResolvedValue({
    data: {
      accessToken: 'jwt-report',
      sessionId: 'tab-delivery-reports',
      user,
    },
  });
  return render(
    <MemoryRouter initialEntries={[route]}>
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

describe('Delivery Partner Reports & Export Workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.URL.createObjectURL = vi.fn(() => 'blob:mock-url');
    window.URL.revokeObjectURL = vi.fn();
    window.print = vi.fn();
    userService.getUnreadNotificationCount.mockResolvedValue({ data: { unreadCount: 0 } });
    cartService.getCart.mockResolvedValue({ items: [] });
    wishlistService.getWishlist.mockResolvedValue({ items: [] });
    deliveryOpsService.getMyDeliveryReport.mockResolvedValue(MOCK_REPORT);
    deliveryOpsService.exportMyDeliveryReport.mockResolvedValue({
      data: new Blob(['mock']),
      headers: { 'content-disposition': 'attachment; filename="delivery-report.pdf"' },
    });
    deliveryOpsService.recordMyPrintAudit.mockResolvedValue({ success: true });
  });

  it('shows Delivery Reports in the Delivery Partner sidebar and Export Report on Delivery History and COD Collections', async () => {
    deliveryOpsService.getMyDeliveries.mockResolvedValue({ content: [], totalPages: 0 });
    deliveryOpsService.getMyCodCollections.mockResolvedValue({ content: [], totalPages: 0 });
    deliveryOpsService.getMyCodSettlements.mockResolvedValue({ content: [], totalPages: 0 });

    renderWithRoute(PARTNER_USER, '/delivery/history');

    await waitFor(() => expect(screen.getByText('Delivery Reports')).toBeInTheDocument());
    const exportBtn = screen.getByRole('button', { name: /Export Report/i });
    expect(exportBtn).toBeInTheDocument();

    await userEvent.click(exportBtn);
    await waitFor(() => expect(screen.getByRole('menuitem', { name: /Download PDF/i })).toBeInTheDocument());
    await userEvent.click(screen.getByRole('menuitem', { name: /Download PDF/i }));
    await waitFor(() =>
      expect(deliveryOpsService.exportMyDeliveryReport).toHaveBeenCalledWith(
        expect.objectContaining({ format: 'PDF', datePreset: 'ALL_TIME' })
      )
    );

    renderWithRoute(PARTNER_USER, '/delivery/cod-collections');
    await waitFor(() => expect(screen.getByText('My COD Collections & Settlements')).toBeInTheDocument());
    expect(screen.getAllByRole('button', { name: /Export Report/i }).length).toBeGreaterThanOrEqual(1);
  });

  it('renders branded Delivery Reports page, summary cards, filters, exports, and print action', async () => {
    renderWithRoute(PARTNER_USER, '/delivery/reports');

    await waitFor(() => expect(screen.getByText(/AWM-DRPT-20261231-000001/)).toBeInTheDocument());
    expect(screen.getByText('Arun Wholesale Mandi')).toBeInTheDocument();
    expect(screen.getByText(/DP-00007/)).toBeInTheDocument();
    expect(screen.getAllByText('Total COD Collected').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Pending Settlement Amount')).toBeInTheDocument();
    expect(screen.getAllByText('AWM-ORD-501').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('AWM-CODS-20261230-000001').length).toBeGreaterThanOrEqual(1);

    // Filter preset: This Month
    await userEvent.click(screen.getByRole('button', { name: 'This Month' }));
    await waitFor(() =>
      expect(deliveryOpsService.getMyDeliveryReport).toHaveBeenCalledWith(
        expect.objectContaining({ datePreset: 'THIS_MONTH' })
      )
    );

    // Export Excel
    await userEvent.click(screen.getByRole('button', { name: /Excel \(\.xlsx\)/i }));
    await waitFor(() =>
      expect(deliveryOpsService.exportMyDeliveryReport).toHaveBeenCalledWith(
        expect.objectContaining({ format: 'EXCEL' })
      )
    );

    // Print Report
    await userEvent.click(screen.getByRole('button', { name: /Print Report/i }));
    expect(window.print).toHaveBeenCalled();
    expect(deliveryOpsService.recordMyPrintAudit).toHaveBeenCalled();
  });

  it('allows Admin to review delivery partner reports and blocks Customers via RBAC', async () => {
    deliveryOpsService.getPartners.mockResolvedValue({
      content: [{ profileId: 7, fullName: 'Ramesh Kumar', vehicleNumber: 'TN09AB1234' }],
    });
    deliveryOpsService.getAdminDeliveryPartnerReport.mockResolvedValue(MOCK_REPORT);
    deliveryOpsService.getDeliveryReportAuditLogs.mockResolvedValue({ content: [] });

    renderWithRoute(ADMIN_USER, '/admin/delivery-reports');
    await waitFor(() => expect(deliveryOpsService.getAdminDeliveryPartnerReport).toHaveBeenCalled());
    await waitFor(() => expect(screen.getByText('Delivery Partner Reports Review')).toBeInTheDocument());

    renderWithRoute(CUSTOMER_USER, '/admin/delivery-reports');
    await waitFor(() => expect(screen.getByText(/Access Denied/i)).toBeInTheDocument());
  });
});
