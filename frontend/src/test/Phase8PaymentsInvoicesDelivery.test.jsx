import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { cartService } from '../services/cartService';
import { invoiceService } from '../services/invoiceService';
import { deliveryOpsService } from '../services/deliveryOpsService';
import * as productService from '../services/productService';
import * as wishlistService from '../services/wishlistService';
import { setTabSessionId } from '../utils/tabSession';

vi.mock('react-leaflet', () => ({
  MapContainer: ({ children }) => <div data-testid="leaflet-map">{children}</div>,
  TileLayer: () => null,
  Marker: ({ children }) => <div>{children}</div>,
  Popup: ({ children }) => <div>{children}</div>,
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

vi.mock('../services/paymentGatewayService', () => ({
  paymentGatewayService: {
    createRazorpayOrder: vi.fn(),
    verifyRazorpayPayment: vi.fn(),
    retryPayment: vi.fn(),
    getPaymentStatus: vi.fn(),
    getMyPayments: vi.fn(),
    getOrderPayments: vi.fn(),
    getAdminGatewayPayments: vi.fn(),
    getAdminPaymentSummary: vi.fn(),
    reconcilePayment: vi.fn(),
    getReconciliationLogs: vi.fn(),
    requestRefund: vi.fn(),
    getMyRefunds: vi.fn(),
    getAdminRefunds: vi.fn(),
    approveRefund: vi.fn(),
    rejectRefund: vi.fn(),
    processRefund: vi.fn(),
  },
}));

vi.mock('../services/invoiceService', () => ({
  invoiceService: {
    getMyInvoices: vi.fn(),
    getInvoiceById: vi.fn(),
    getInvoiceByOrder: vi.fn(),
    downloadInvoicePdf: vi.fn(),
    emailInvoice: vi.fn(),
    getMyCreditNotes: vi.fn(),
    getAdminInvoices: vi.fn(),
    generateInvoiceForOrder: vi.fn(),
    createCreditNote: vi.fn(),
    getAdminCreditNotes: vi.fn(),
    getTaxSettings: vi.fn(),
    updateTaxSettings: vi.fn(),
    getProductTaxRates: vi.fn(),
    configureProductTaxRate: vi.fn(),
  },
}));

vi.mock('../services/deliveryOpsService', () => ({
  deliveryOpsService: {
    calculateCharge: vi.fn(),
    getOrderTracking: vi.fn(),
    trackByOrderNumber: vi.fn(),
    generateCustomerDeliveryOtp: vi.fn(),
    getAdminDeliveries: vi.fn(),
    getAdminDeliveryDetails: vi.fn(),
    createDeliveryForOrder: vi.fn(),
    assignDeliveryPartner: vi.fn(),
    rescheduleDelivery: vi.fn(),
    adminOverrideComplete: vi.fn(),
    getDeliveryReports: vi.fn(),
    getPartners: vi.fn(),
    getAvailablePartners: vi.fn(),
    updateAdminPartnerProfile: vi.fn(),
    getUnsettledCodCollections: vi.fn(),
    getCodSettlements: vi.fn(),
    createCodSettlement: vi.fn(),
    getMyPartnerProfile: vi.fn(),
    updateMyPartnerProfile: vi.fn(),
    getMyDeliveries: vi.fn(),
    getMyDeliveryDetails: vi.fn(),
    updateDeliveryStatus: vi.fn(),
    submitPartnerLocation: vi.fn(),
    verifyDeliveryOtp: vi.fn(),
    recordCodCollection: vi.fn(),
    getMyCodCollections: vi.fn(),
    getMyCodSettlements: vi.fn(),
  },
}));

vi.mock('../services/erpService', () => ({
  erpService: {
    getMyCredit: vi.fn(),
    getMyPayments: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: { getCart: vi.fn() },
}));
vi.mock('../services/addressService', () => ({
  addressService: { listAddresses: vi.fn() },
}));
vi.mock('../services/deliveryService', () => ({
  deliveryService: { checkServiceability: vi.fn() },
}));
vi.mock('../services/orderService', () => ({
  orderService: { getMyOrders: vi.fn(), getAdminOrders: vi.fn() },
}));
vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
}));
vi.mock('../services/productService', () => ({
  getProducts: vi.fn(),
}));

function renderApp(user, initialRoute) {
  setTabSessionId('test-tab-phase8');
  authService.refresh.mockResolvedValue({
    data: {
      accessToken: 'jwt-phase8',
      sessionId: 'test-tab-phase8',
      user,
    },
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

const CUSTOMER_USER = {
  id: 11,
  fullName: 'Arjun Buyer',
  email: 'arjun@test.com',
  roles: ['CUSTOMER'],
  permissions: [
    'VIEW_CATALOGUE',
    'MANAGE_OWN_CART',
    'PLACE_ORDERS',
    'VIEW_OWN_ORDERS',
    'MANAGE_RETURNS',
    'TRACK_OWN_ORDER',
    'VIEW_CUSTOMER_LEDGER',
  ],
};

const PARTNER_USER = {
  id: 22,
  fullName: 'Karthik Driver',
  email: 'driver@test.com',
  roles: ['DELIVERY_PARTNER'],
  permissions: [
    'UPDATE_ASSIGNED_DELIVERY',
    'SUBMIT_DELIVERY_LOCATION',
    'VERIFY_DELIVERY_OTP',
    'RECORD_COD_COLLECTION',
    'MANAGE_OWN_PROFILE',
  ],
};

const SUPER_ADMIN_USER = {
  id: 1,
  fullName: 'Arun SuperAdmin',
  email: 'admin@test.com',
  roles: ['SUPER_ADMIN'],
  permissions: [
    'VIEW_PAYMENTS',
    'RECONCILE_PAYMENTS',
    'PROCESS_REFUNDS',
    'MANAGE_INVOICES',
    'MANAGE_TAX_SETTINGS',
    'ASSIGN_DELIVERIES',
    'MANAGE_DELIVERY_PARTNERS',
    'APPROVE_COD_SETTLEMENT',
    'VIEW_DELIVERY_REPORTS',
  ],
};

describe('Phase 8 Payments, GST Invoices & Delivery Workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    cartService.getCart.mockResolvedValue({
      items: [{ productId: 10, productName: 'Tomato', quantity: 5, sellingUnit: 'KG', applicableUnitPrice: 40, lineTotalWithTax: 200 }],
      estimatedTotal: 200,
      estimatedSubtotal: 200,
    });
    wishlistService.getWishlist.mockResolvedValue({ items: [] });
  });

  it('displays customer order tracking map and customer-only delivery OTP generation', async () => {
    deliveryOpsService.trackByOrderNumber.mockResolvedValue({
      orderId: 501,
      orderNumber: 'AWM-ORD-501',
      orderStatus: 'OUT_FOR_DELIVERY',
      paymentStatus: 'PENDING',
      deliveryTrackingNumber: 'AWM-TRK-501',
      deliveryStatus: 'OUT_FOR_DELIVERY',
      deliveryPartnerName: 'Karthik Driver',
      deliveryPartnerVehicle: 'Mini Tempo (TN09AB1234)',
      otpActive: true,
      otpExpiresAt: new Date(Date.now() + 3600000).toISOString(),
      latestLocation: { latitude: 13.0715, longitude: 80.1982, recordedAt: new Date().toISOString() },
      timeline: [{ newStatus: 'OUT_FOR_DELIVERY', remarks: 'Departed mandi yard', createdAt: new Date().toISOString() }],
    });
    deliveryOpsService.generateCustomerDeliveryOtp.mockResolvedValue({
      otp: '749201',
      expiresAt: new Date(Date.now() + 3600000).toISOString(),
    });

    renderApp(CUSTOMER_USER, '/orders/AWM-ORD-501/track');

    await waitFor(() => expect(screen.getByText('AWM-TRK-501')).toBeInTheDocument());
    expect(screen.getByTestId('leaflet-map')).toBeInTheDocument();

    const otpBtn = screen.getByRole('button', { name: /Resend & Display Fresh Delivery OTP/i });
    await userEvent.click(otpBtn);

    await waitFor(() => expect(screen.getByText('749201')).toBeInTheDocument());
  });

  it('allows customer to view invoices and credit notes cleanly', async () => {
    invoiceService.getMyInvoices.mockResolvedValue({
      content: [
        {
          id: 90,
          invoiceNumber: 'AWM/26-27/000090',
          orderNumber: 'AWM-ORD-501',
          documentType: 'BILL_OF_SUPPLY',
          invoiceDate: '2026-12-25',
          paymentStatus: 'PAID',
          totalAmount: 500,
        },
      ],
      totalPages: 1,
    });
    invoiceService.getMyCreditNotes.mockResolvedValue([]);

    renderApp(CUSTOMER_USER, '/customer/invoices');

    await waitFor(() => expect(screen.getByText('AWM/26-27/000090')).toBeInTheDocument());
  });

  it('lets delivery partner record COD collection and verify OTP on DeliveryDetails', async () => {
    deliveryOpsService.getMyDeliveryDetails.mockResolvedValue({
      id: 77,
      trackingNumber: 'AWM-TRK-77',
      orderNumber: 'AWM-ORD-77',
      paymentMethod: 'CASH_ON_DELIVERY',
      paymentStatus: 'PENDING',
      customerName: 'Arjun Buyer',
      customerPhone: '+919800000002',
      deliveryStatus: 'OUT_FOR_DELIVERY',
      totalPackageWeightKg: 50,
      codExpectedAmount: 1250,
      codCollectedAmount: 0,
      statusHistory: [],
    });
    deliveryOpsService.recordCodCollection.mockResolvedValue({ collectedAmount: 1250 });

    renderApp(PARTNER_USER, '/delivery/assignments/77');

    await waitFor(() => expect(screen.getByText('Record COD Payment Collection')).toBeInTheDocument());
    await userEvent.click(screen.getByRole('button', { name: /Confirm COD Collected/i }));

    await waitFor(() => expect(deliveryOpsService.recordCodCollection).toHaveBeenCalled());
  });

  it('enforces RBAC by blocking customers from Admin Delivery Queue and lets Super Admin open GST setup', async () => {
    renderApp(CUSTOMER_USER, '/admin/deliveries');
    await waitFor(() => expect(screen.getByText(/Access Denied/i)).toBeInTheDocument());

    invoiceService.getTaxSettings.mockResolvedValue({
      gstRegistered: false,
      legalBusinessName: 'Arun Wholesale Mandi',
      stateName: 'Tamil Nadu',
      stateCode: '33',
      invoicePrefix: 'AWM',
      financialYearCode: '26-27',
    });
    productService.getProducts.mockResolvedValue({ content: [] });

    renderApp(SUPER_ADMIN_USER, '/admin/gst-settings');
    await waitFor(() => expect(screen.getByText('Business GST Registration')).toBeInTheDocument());
  });
});
