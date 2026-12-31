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
import { addressService } from '../services/addressService';
import { deliveryService } from '../services/deliveryService';
import { checkoutService } from '../services/checkoutService';
import { orderService } from '../services/orderService';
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
    updateAddress: vi.fn(),
    deleteAddress: vi.fn(),
    setDefaultAddress: vi.fn(),
  },
}));

vi.mock('../services/deliveryService', () => ({
  deliveryService: {
    checkServiceability: vi.fn(),
    getSlotsForDate: vi.fn(),
    listActiveZones: vi.fn(),
    listAllZonesAdmin: vi.fn(),
    createZoneAdmin: vi.fn(),
    updateZoneAdmin: vi.fn(),
    toggleZoneStatusAdmin: vi.fn(),
    listAllSlotsAdmin: vi.fn(),
    createSlotAdmin: vi.fn(),
    updateSlotAdmin: vi.fn(),
  },
}));

vi.mock('../services/checkoutService', () => ({
  checkoutService: {
    generateQuote: vi.fn(),
    getQuote: vi.fn(),
    placeOrder: vi.fn(),
  },
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    getMyOrders: vi.fn(),
    getMyOrderDetails: vi.fn(),
    cancelMyOrder: vi.fn(),
    reorder: vi.fn(),
    searchOrdersAdmin: vi.fn(),
    getOrderDetailsAdmin: vi.fn(),
    updateOrderStatusAdmin: vi.fn(),
    updateCodPaymentStatusAdmin: vi.fn(),
    getOrderReportAdmin: vi.fn(),
    downloadOrderReportCsvAdmin: vi.fn(),
    getSupplierOrders: vi.fn(),
    getSupplierOrderDetails: vi.fn(),
    updateSupplierOrderStatus: vi.fn(),
  },
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
  getWishlistCount: vi.fn(),
  addWishlistItem: vi.fn(),
  removeWishlistItem: vi.fn(),
}));

const CUSTOMER_USER = {
  id: 11,
  fullName: 'Kovai Supermart',
  email: 'buyer@freshbulk.test',
  roles: ['CUSTOMER'],
  permissions: ['VIEW_CATALOGUE', 'MANAGE_OWN_WISHLIST', 'MANAGE_OWN_CART', 'VIEW_OWN_ORDERS', 'PLACE_ORDERS', 'CANCEL_OWN_ORDERS', 'MANAGE_OWN_PROFILE'],
  accountStatus: 'ACTIVE',
  emailVerified: true,
};

const ADMIN_USER = {
  id: 1,
  fullName: 'Admin User',
  email: 'admin@freshbulk.test',
  roles: ['ADMIN'],
  permissions: ['MANAGE_ORDERS', 'MANAGE_DELIVERY_ZONES', 'VIEW_ORDER_REPORTS', 'MANAGE_OWN_PROFILE'],
  accountStatus: 'ACTIVE',
  emailVerified: true,
};

const SUPPLIER_USER = {
  id: 21,
  fullName: 'Cauvery Agro',
  email: 'supplier@freshbulk.test',
  roles: ['SUPPLIER'],
  permissions: ['MANAGE_OWN_SUPPLIER_ORDERS', 'VIEW_OWN_ORDERS', 'MANAGE_OWN_PROFILE'],
  accountStatus: 'ACTIVE',
  emailVerified: true,
};

const SAMPLE_CART = {
  cartId: 100,
  itemCount: 1,
  totalQuantity: 50,
  baseSubtotal: 1500,
  wholesaleSubtotal: 1200,
  totalDiscount: 300,
  taxAmount: 0,
  estimatedDeliveryCharge: 150,
  estimatedTotal: 1350,
  currency: 'INR',
  checkoutEligible: true,
  blockingMessages: [],
  items: [
    {
      id: 501,
      productId: 101,
      productName: 'Nattu Tomato',
      slug: 'nattu-tomato',
      sku: 'AWM-TOM-0001',
      categoryName: 'Fresh Vegetables',
      categorySlug: 'fresh-vegetables',
      supplierId: 10,
      supplierName: 'Cauvery Agro',
      primaryImageUrl: null,
      sellingUnit: 'KG',
      qualityGrade: 'GRADE_A',
      quantity: 50,
      minimumOrderQuantity: 10,
      quantityIncrement: 5,
      baseUnitPrice: 30,
      applicableUnitPrice: 24,
      appliedTierMinimumQuantity: 50,
      lineBaseAmount: 1500,
      lineDiscountAmount: 300,
      lineSubtotal: 1200,
      taxRate: 0,
      lineTaxAmount: 0,
      lineTotalWithTax: 1200,
      availableStock: 200,
      available: true,
      availabilityStatus: 'IN_STOCK',
    },
  ],
};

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
  Object.defineProperty(globalThis, 'localStorage', {
    value: createMemoryStorage(),
    configurable: true,
  });
}

if (typeof globalThis.sessionStorage === 'undefined' || typeof globalThis.sessionStorage?.clear !== 'function') {
  Object.defineProperty(globalThis, 'sessionStorage', {
    value: createMemoryStorage(),
    configurable: true,
  });
}

function renderWithAuth(user, route) {
  globalThis.sessionStorage.clear();
  globalThis.localStorage.clear();
  setTabSessionId('sess-test-6');
  authService.refresh.mockResolvedValue({
    data: {
      accessToken: 'jwt-test',
      sessionId: 'sess-test-6',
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

describe('Phase 6 Cart, Checkout & Order Management UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    wishlistService.getWishlistCount.mockResolvedValue(0);
    cartService.getCart.mockResolvedValue(SAMPLE_CART);
  });

  it('renders persistent wholesale cart and completes multi-step COD checkout flow', async () => {
    const user = userEvent.setup();
    addressService.listAddresses.mockResolvedValue({
      data: [
        {
          id: 90,
          addressType: 'BUSINESS',
          recipientName: 'Kovai Buyer',
          phoneNumber: '+919876543210',
          addressLine1: '14 Market Road',
          city: 'Chennai',
          state: 'Tamil Nadu',
          postalCode: '600092',
          default: true,
        },
      ],
    });
    deliveryService.checkServiceability.mockResolvedValue({
      serviceable: true,
      postalCode: '600092',
      message: 'Serviceable under Chennai Koyambedu Metro.',
      calculatedDeliveryCharge: 150,
      earliestDeliveryDate: '2026-12-25',
      availableSlots: [
        { id: 1, label: 'Early Mandi Dispatch (05:00 - 09:00)', remainingCapacity: 20, available: true },
      ],
    });
    checkoutService.generateQuote.mockResolvedValue({
      id: 77,
      quoteToken: 'QT-TEST6',
      deliveryMethod: 'STANDARD',
      paymentMethod: 'CASH_ON_DELIVERY',
      subtotal: 1200,
      discountAmount: 300,
      taxAmount: 0,
      deliveryCharge: 150,
      totalAmount: 1350,
      eligibleToPlaceOrder: true,
      blockingReasons: [],
      items: SAMPLE_CART.items,
    });
    checkoutService.placeOrder.mockResolvedValue({
      id: 88,
      orderNumber: 'AWM-20261224-000001',
      orderStatus: 'PLACED',
      paymentStatus: 'PENDING',
      paymentMethod: 'CASH_ON_DELIVERY',
      deliveryMethod: 'STANDARD',
      totalAmount: 1350,
      items: [
        {
          id: 1,
          productNameSnapshot: 'Nattu Tomato',
          supplierName: 'Cauvery Agro',
          quantity: 50,
          unit: 'KG',
          unitPrice: 24,
          totalPrice: 1200,
        },
      ],
    });

    renderWithAuth(CUSTOMER_USER, '/checkout');

    expect(await screen.findByText('Wholesale Checkout')).toBeInTheDocument();
    expect(await screen.findByText('Serviceable under Chennai Koyambedu Metro.')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Continue to Schedule & Payment/i }));
    await user.click(screen.getByRole('button', { name: /Verify Live Quote & Review/i }));

    expect(await screen.findByText(/Quote #QT-TEST6/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Place Wholesale Order \(COD\)/i }));

    expect(await screen.findByText('Wholesale Order Confirmed!')).toBeInTheDocument();
    expect(screen.getByText('AWM-20261224-000001')).toBeInTheDocument();
  });

  it('displays customer order details and cancels order prior to dispatch', async () => {
    const user = userEvent.setup();
    orderService.getMyOrderDetails.mockResolvedValue({
      id: 88,
      orderNumber: 'AWM-20261224-000001',
      orderStatus: 'PLACED',
      paymentStatus: 'PENDING',
      paymentMethod: 'CASH_ON_DELIVERY',
      deliveryMethod: 'STANDARD',
      subtotal: 1200,
      discountAmount: 300,
      taxAmount: 0,
      deliveryCharge: 150,
      totalAmount: 1350,
      cancellable: true,
      placedAt: new Date().toISOString(),
      items: [],
      timeline: [
        { id: 1, newStatus: 'PLACED', customerVisibleMessage: 'Order placed', createdAt: new Date().toISOString() },
      ],
    });
    orderService.cancelMyOrder.mockResolvedValue({
      id: 88,
      orderNumber: 'AWM-20261224-000001',
      orderStatus: 'CANCELLED',
      paymentStatus: 'CANCELLED',
      paymentMethod: 'CASH_ON_DELIVERY',
      deliveryMethod: 'STANDARD',
      subtotal: 1200,
      discountAmount: 300,
      taxAmount: 0,
      deliveryCharge: 150,
      totalAmount: 1350,
      cancellable: false,
      placedAt: new Date().toISOString(),
      items: [],
      timeline: [],
    });

    renderWithAuth(CUSTOMER_USER, '/orders/AWM-20261224-000001');
    expect(await screen.findByRole('button', { name: /Cancel Order/i })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Cancel Order/i }));
    await user.click(screen.getByRole('button', { name: /Confirm Cancellation/i }));

    await waitFor(() => {
      expect(screen.getByText(/Order cancelled and reserved inventory has been released/i)).toBeInTheDocument();
    });
  });

  it('renders admin order management and supplier order queue cleanly', async () => {
    orderService.searchOrdersAdmin.mockResolvedValue({
      content: [
        {
          id: 88,
          orderNumber: 'AWM-20261224-000001',
          customerName: 'Kovai Buyer',
          customerEmail: 'buyer@freshbulk.test',
          orderStatus: 'PLACED',
          paymentStatus: 'PENDING',
          deliveryMethod: 'STANDARD',
          totalAmount: 1350,
          placedAt: new Date().toISOString(),
        },
      ],
      page: 0,
      totalPages: 1,
    });

    const adminView = renderWithAuth(ADMIN_USER, '/admin/orders');
    expect(await screen.findByRole('heading', { name: 'Order Management' })).toBeInTheDocument();
    expect(await screen.findByText('AWM-20261224-000001')).toBeInTheDocument();
    adminView.unmount();

    orderService.getSupplierOrders.mockResolvedValue({
      content: [
        {
          id: 401,
          fulfillmentNumber: 'AWM-20261224-000001-S01',
          orderNumber: 'AWM-20261224-000001',
          fulfillmentStatus: 'CONFIRMED',
          customerName: 'Kovai Buyer',
          subtotal: 1200,
          items: [{}],
        },
      ],
      page: 0,
      totalPages: 1,
    });

    renderWithAuth(SUPPLIER_USER, '/supplier/orders');
    expect(await screen.findByRole('heading', { name: 'Supplier Orders & Fulfillments' })).toBeInTheDocument();
    expect(await screen.findByText('AWM-20261224-000001-S01')).toBeInTheDocument();
  });
});
