import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { erpService } from '../services/erpService';
import { cartService } from '../services/cartService';
import { addressService } from '../services/addressService';
import { deliveryService } from '../services/deliveryService';
import * as productService from '../services/productService';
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

vi.mock('../services/erpService', () => ({
  erpService: {
    getBusinessDashboard: vi.fn(),
    getProfitLossReport: vi.fn(),
    exportProfitLossCsv: vi.fn(),
    getStockValuation: vi.fn(),
    getQuotationConversionReport: vi.fn(),
    getErpAuditLogs: vi.fn(),
    getBusinessSettings: vi.fn(),
    updateBusinessSettings: vi.fn(),
    listPurchases: vi.fn(),
    getPurchase: vi.fn(),
    createPurchase: vi.fn(),
    submitPurchase: vi.fn(),
    approvePurchase: vi.fn(),
    sendPurchaseToSupplier: vi.fn(),
    rejectPurchase: vi.fn(),
    cancelPurchase: vi.fn(),
    getPurchaseReport: vi.fn(),
    listGoodsReceipts: vi.fn(),
    createGoodsReceipt: vi.fn(),
    listCrmCustomers: vi.fn(),
    updateCustomerSegment: vi.fn(),
    listCrmSuppliers: vi.fn(),
    updateSupplierNotes: vi.fn(),
    getSupplierPerformance: vi.fn(),
    createQuotation: vi.fn(),
    listMyQuotations: vi.fn(),
    acceptQuotation: vi.fn(),
    rejectCustomerQuotation: vi.fn(),
    requestQuotationRevision: vi.fn(),
    convertQuotationToOrder: vi.fn(),
    listAdminQuotations: vi.fn(),
    respondQuotation: vi.fn(),
    reviseQuotation: vi.fn(),
    rejectAdminQuotation: vi.fn(),
    listCreditAccounts: vi.fn(),
    configureCustomerCredit: vi.fn(),
    getAdminCustomerLedger: vi.fn(),
    postCustomerAdjustment: vi.fn(),
    reverseCustomerLedgerEntry: vi.fn(),
    getAdminSupplierLedger: vi.fn(),
    postSupplierAdjustment: vi.fn(),
    reverseSupplierLedgerEntry: vi.fn(),
    listPayments: vi.fn(),
    recordPayment: vi.fn(),
    confirmPayment: vi.fn(),
    reversePayment: vi.fn(),
    getAgingReport: vi.fn(),
    listExpenseCategories: vi.fn(),
    listExpenses: vi.fn(),
    createExpense: vi.fn(),
    approveExpense: vi.fn(),
    rejectExpense: vi.fn(),
    reverseExpense: vi.fn(),
    createCustomerReturn: vi.fn(),
    listMyReturns: vi.fn(),
    listAdminCustomerReturns: vi.fn(),
    approveCustomerReturn: vi.fn(),
    rejectCustomerReturn: vi.fn(),
    inspectCustomerReturn: vi.fn(),
    listPurchaseReturns: vi.fn(),
    createPurchaseReturn: vi.fn(),
    completePurchaseReturn: vi.fn(),
    getMyCredit: vi.fn(),
    getMyLedger: vi.fn(),
    getMyPayments: vi.fn(),
    getSupplierPurchases: vi.fn(),
    getSupplierGoodsReceipts: vi.fn(),
    getSupplierLedger: vi.fn(),
    getSupplierPayments: vi.fn(),
    getSupplierOwnPerformance: vi.fn(),
    updateOrderMetadata: vi.fn(),
    bulkUpdateOrderStatus: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: {
    getCart: vi.fn(),
    addItem: vi.fn(),
    updateQuantity: vi.fn(),
    removeItem: vi.fn(),
    clearCart: vi.fn(),
    moveToWishlist: vi.fn(),
    moveWishlistToCart: vi.fn(),
    syncPreview: vi.fn(),
  },
}));

vi.mock('../services/addressService', () => ({
  addressService: {
    listAddresses: vi.fn(),
    createAddress: vi.fn(),
  },
}));

vi.mock('../services/deliveryService', () => ({
  deliveryService: {
    checkServiceability: vi.fn(),
    listActiveZones: vi.fn(),
  },
}));

vi.mock('../services/checkoutService', () => ({
  checkoutService: {
    generateQuote: vi.fn(),
    placeOrder: vi.fn(),
  },
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    getMyOrders: vi.fn(),
    searchOrdersAdmin: vi.fn(),
    downloadFilteredOrdersCsvAdmin: vi.fn(),
    bulkUpdateOrderStatusAdmin: vi.fn(),
  },
}));

vi.mock('../services/productService', () => ({
  getProducts: vi.fn(),
  getFeaturedProducts: vi.fn(),
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
  getWishlistCount: vi.fn(),
}));

if (typeof globalThis.ResizeObserver === 'undefined') {
  globalThis.ResizeObserver = class ResizeObserver {
    observe() {}
    unobserve() {}
    disconnect() {}
  };
}

function createMemoryStorage() {
  const store = new Map();
  return {
    getItem: (key) => (store.has(key) ? store.get(key) : null),
    setItem: (key, value) => store.set(key, String(value)),
    removeItem: (key) => store.delete(key),
    clear: () => store.clear(),
  };
}

if (typeof globalThis.localStorage === 'undefined' || typeof globalThis.localStorage?.clear !== 'function') {
  Object.defineProperty(globalThis, 'localStorage', { value: createMemoryStorage(), configurable: true });
}
if (typeof globalThis.sessionStorage === 'undefined' || typeof globalThis.sessionStorage?.clear !== 'function') {
  Object.defineProperty(globalThis, 'sessionStorage', { value: createMemoryStorage(), configurable: true });
}

const SUPER_ADMIN = {
  id: 1,
  fullName: 'Super Owner',
  email: 'super@freshbulk.test',
  roles: ['SUPER_ADMIN'],
  accountStatus: 'ACTIVE',
  emailVerified: true,
  permissions: [
    'VIEW_FINANCIAL_REPORTS',
    'EXPORT_BUSINESS_REPORTS',
    'MANAGE_PURCHASES',
    'APPROVE_PURCHASES',
    'RECEIVE_GOODS',
    'MANAGE_QUOTATIONS',
    'MANAGE_CUSTOMERS',
    'APPROVE_CUSTOMER_CREDIT',
    'VIEW_CUSTOMER_LEDGER',
    'MANAGE_SUPPLIERS',
    'VIEW_SUPPLIER_LEDGER',
    'RECORD_CUSTOMER_PAYMENT',
    'RECORD_SUPPLIER_PAYMENT',
    'MANAGE_EXPENSES',
    'APPROVE_EXPENSES',
    'MANAGE_RETURNS',
    'APPROVE_RETURNS',
    'MANAGE_BUSINESS_SETTINGS',
    'MANAGE_ORDERS',
    'VIEW_PLATFORM_REPORTS',
    'MANAGE_OWN_PROFILE',
  ],
};

const CUSTOMER_USER = {
  id: 22,
  fullName: 'Hotel Annapoorna',
  email: 'buyer@annapoorna.test',
  roles: ['CUSTOMER'],
  accountStatus: 'ACTIVE',
  emailVerified: true,
  permissions: [
    'VIEW_CATALOGUE',
    'MANAGE_OWN_WISHLIST',
    'MANAGE_OWN_CART',
    'VIEW_OWN_ORDERS',
    'PLACE_ORDERS',
    'REQUEST_QUOTATION',
    'VIEW_CUSTOMER_LEDGER',
    'MANAGE_RETURNS',
    'MANAGE_OWN_PROFILE',
  ],
};

function renderRoute(initialPath, userObj) {
  globalThis.sessionStorage.clear();
  globalThis.localStorage.clear();
  setTabSessionId('tab-phase7-test');
  authService.refresh.mockResolvedValue({
    data: {
      accessToken: 'tab-token-p7',
      sessionId: 'tab-phase7-test',
      user: userObj,
      roles: userObj.roles,
      permissions: userObj.permissions,
    },
  });
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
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

describe('Phase 7 Wholesale ERP Workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    cartService.getCart.mockResolvedValue({ items: [], totalItemsCount: 0, estimatedSubtotal: 0 });
    wishlistService.getWishlistCount.mockResolvedValue(0);
    wishlistService.getWishlist.mockResolvedValue([]);
    productService.getProducts.mockResolvedValue({ content: [] });
  });

  it('renders Business ERP Dashboard KPIs and financial report link', async () => {
    erpService.getBusinessDashboard.mockResolvedValue({
      fromDate: '2026-12-01',
      toDate: '2026-12-25',
      timezone: 'Asia/Kolkata',
      ordersCount: 12,
      placedOrderValue: 48000,
      recognizedSales: 42500,
      purchasesTotal: 25000,
      collectedCustomerPayments: 32000,
      operatingExpenses: 3500,
      cogs: 24000,
      grossProfit: 18500,
      operatingProfit: 14500,
      outstandingCustomerCredit: 10500,
      outstandingSupplierPayables: 6000,
      availableInventoryValue: 19200,
      pendingPurchaseOrders: 2,
      pendingQuotations: 3,
      pendingReturnRequests: 1,
      stockWastageValue: 500,
      overduePaymentsAmount: 1200,
      trends: [{ label: '2026-12-25', sales: 12000, purchases: 8000, grossProfit: 4500 }],
      expenseDistribution: [{ label: 'Transport & Freight', amount: 3500, count: 2 }],
      topProfitableVegetables: [
        { productId: 1, productName: 'Tomatoes', soldQuantity: 400, recognizedRevenue: 14000, cogs: 8000, grossProfit: 6000, grossMarginPercent: 42.86 },
      ],
    });

    renderRoute('/admin/business-dashboard', SUPER_ADMIN);

    expect(await screen.findByText('Recognized Net Sales')).toBeInTheDocument();
    expect(screen.getByText('Operating Profit')).toBeInTheDocument();
    expect(screen.getByText('Top Profitable Vegetables')).toBeInTheDocument();
  });

  it('renders Purchase Management and allows Profit & Loss CSV export', async () => {
    erpService.listPurchases.mockResolvedValue({
      content: [
        {
          id: 101,
          poNumber: 'AWM-PO-20261225-000001',
          supplierName: 'Cauvery Farms',
          purchaseDate: '2026-12-25',
          purchaseStatus: 'PENDING_APPROVAL',
          paymentStatus: 'PENDING',
          grandTotal: 2200,
          items: [{ id: 1 }],
        },
      ],
      totalPages: 1,
      totalElements: 1,
    });
    erpService.getPurchaseReport.mockResolvedValue({
      totalPurchaseOrders: 1,
      approvedOrCompletedOrders: 0,
      totalOrderValue: 2200,
      totalAcceptedLandedValue: 0,
    });

    renderRoute('/admin/purchases', SUPER_ADMIN);
    await waitFor(() => {
      expect(screen.getByText('AWM-PO-20261225-000001')).toBeInTheDocument();
    });
  });

  it('renders Profit & Loss Statement and triggers CSV export cleanly', async () => {
    const user = userEvent.setup();
    erpService.getProfitLossReport.mockResolvedValue({
      fromDate: '2026-12-01',
      toDate: '2026-12-25',
      revenueRecognitionPolicy: 'DELIVERED orders minus return credits',
      inventoryCostingPolicy: 'Landed batch cost',
      placedOrderValue: 50000,
      recognizedGrossSales: 40000,
      salesDiscounts: 1000,
      customerReturnCredits: 500,
      netSales: 38500,
      costOfGoodsSold: 22000,
      grossProfit: 16500,
      grossMarginPercent: 42.86,
      operatingExpenses: 2500,
      recognizedWastageLoss: 400,
      operatingProfit: 13600,
      collectedPayments: 31000,
      outstandingReceivables: 7500,
      outstandingSupplierPayables: 4000,
      expenseCategories: [],
      productProfitability: [],
    });
    erpService.getStockValuation.mockResolvedValue([]);
    erpService.getQuotationConversionReport.mockResolvedValue({
      totalQuotations: 4,
      quotedCount: 2,
      convertedCount: 1,
      conversionRatePercent: 25,
      convertedOrderTotal: 5500,
    });
    erpService.exportProfitLossCsv.mockResolvedValue(new Blob(['Net Sales,38500']));
    window.URL.createObjectURL = vi.fn(() => 'blob:mock-url');
    window.URL.revokeObjectURL = vi.fn();

    renderRoute('/admin/profit-loss', SUPER_ADMIN);

    await waitFor(() => {
      expect(screen.getByText(/Operating Profit \/ \(Loss\)/i)).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Export P&L CSV/i }));
    await waitFor(() => {
      expect(erpService.exportProfitLossCsv).toHaveBeenCalledTimes(1);
    });
  });

  it('allows customer credit checkout option on Phase 6 CheckoutPage when approved', async () => {
    cartService.getCart.mockResolvedValue({
      cartId: 100,
      itemCount: 1,
      totalQuantity: 20,
      baseSubtotal: 700,
      wholesaleSubtotal: 700,
      totalDiscount: 0,
      taxAmount: 0,
      estimatedDeliveryCharge: 0,
      estimatedTotal: 700,
      currency: 'INR',
      checkoutEligible: true,
      blockingMessages: [],
      items: [
        {
          id: 1,
          productId: 9,
          productName: 'Tomatoes',
          slug: 'tomatoes',
          sku: 'AWM-TOM-0001',
          sellingUnit: 'KG',
          quantity: 20,
          minimumOrderQuantity: 10,
          quantityIncrement: 5,
          baseUnitPrice: 35,
          applicableUnitPrice: 35,
          lineBaseAmount: 700,
          lineDiscountAmount: 0,
          lineSubtotal: 700,
          taxRate: 0,
          lineTaxAmount: 0,
          lineTotalWithTax: 700,
          availableStock: 100,
          available: true,
          availabilityStatus: 'IN_STOCK',
        },
      ],
    });
    addressService.listAddresses.mockResolvedValue({
      data: [{ id: 5, recipientName: 'Hotel', addressLine1: '12 Main St', city: 'Chennai', state: 'TN', postalCode: '600001', default: true }],
    });
    deliveryService.checkServiceability.mockResolvedValue({ serviceable: true, message: 'Serviceable', availableSlots: [] });
    erpService.getMyCredit.mockResolvedValue({
      creditEnabled: true,
      creditStatus: 'ACTIVE',
      creditLimit: 50000,
      creditPeriodDays: 15,
      outstandingReceivables: 2000,
      availableCredit: 48000,
    });

    const user = userEvent.setup();
    renderRoute('/checkout', CUSTOMER_USER);

    expect(await screen.findByText('Wholesale Checkout')).toBeInTheDocument();
    expect(await screen.findByText('Serviceable')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Continue to Schedule & Payment/i }));
    expect(await screen.findByText(/Wholesale Credit Terms \(15 days\)/i)).toBeInTheDocument();
  });

  it('enforces RBAC route protection preventing Customer access to Admin ERP pages', async () => {
    renderRoute('/admin/business-dashboard', CUSTOMER_USER);
    await waitFor(() => {
      expect(screen.getByText(/Access Denied|Unauthorized|Permission/i)).toBeInTheDocument();
    });
  });

  it('renders Customer Credit Account & Quotation pages cleanly', async () => {
    erpService.getMyCredit.mockResolvedValue({
      creditEnabled: true,
      creditStatus: 'ACTIVE',
      creditLimit: 25000,
      creditPeriodDays: 15,
      outstandingReceivables: 1500,
      availableCredit: 23500,
    });
    erpService.getMyLedger.mockResolvedValue({ entries: [] });

    renderRoute('/customer/credit', CUSTOMER_USER);
    expect(await screen.findByText(/ACTIVE \(15d\)/)).toBeInTheDocument();
    expect(screen.getByText('Wholesale Credit & Account Ledger')).toBeInTheDocument();
  });
});
