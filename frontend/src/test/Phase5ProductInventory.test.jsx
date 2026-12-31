import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import ProductManagementView from '../components/inventory/ProductManagementView';
import DailyPriceManagementView from '../components/inventory/DailyPriceManagementView';
import InventoryDashboardView from '../components/inventory/InventoryDashboardView';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import * as categoryService from '../services/categoryService';
import * as productService from '../services/productService';
import * as wishlistService from '../services/wishlistService';
import { inventoryService } from '../services/inventoryService';
import { pricingService } from '../services/pricingService';
import { reportService } from '../services/reportService';
import { closeTabCoordination } from '../utils/tabSession';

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

vi.mock('../services/authService', () => ({
  authService: {
    login: vi.fn(),
    refresh: vi.fn(),
    getMe: vi.fn(),
    logout: vi.fn(),
    logoutAll: vi.fn(),
  },
}));

vi.mock('../services/categoryService', () => ({
  getCategories: vi.fn(),
  getCategoryBySlug: vi.fn(),
  getAdminCategories: vi.fn(),
  createAdminCategory: vi.fn(),
  updateAdminCategory: vi.fn(),
  updateAdminCategoryStatus: vi.fn(),
  deleteAdminCategory: vi.fn(),
}));

vi.mock('../services/productService', () => ({
  getProducts: vi.fn(),
  getFeaturedProducts: vi.fn(),
  getProductBySlug: vi.fn(),
  getRelatedProducts: vi.fn(),
  getBulkPricing: vi.fn(),
  getSearchSuggestions: vi.fn(),
  previewWholesalePrice: vi.fn(),
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
  getWishlistCount: vi.fn(),
  addWishlistItem: vi.fn(),
  removeWishlistItem: vi.fn(),
}));

vi.mock('../services/inventoryService', () => ({
  inventoryService: {
    listManagedProducts: vi.fn(),
    listApprovedSuppliers: vi.fn(),
    approveProduct: vi.fn(),
    rejectProduct: vi.fn(),
    updateProductStatus: vi.fn(),
    submitProductForApproval: vi.fn(),
    listInventory: vi.fn(),
    listBatches: vi.fn(),
    triggerExpirySweep: vi.fn(),
  },
}));

vi.mock('../services/pricingService', () => ({
  pricingService: {
    updateProductPrice: vi.fn(),
    bulkUpdateAdminPrices: vi.fn(),
    getPriceHistory: vi.fn(),
    getBulkPricingTiers: vi.fn(),
    replaceBulkPricingTiers: vi.fn(),
  },
}));

vi.mock('../services/reportService', () => ({
  reportService: {
    getInventoryDashboard: vi.fn(),
    exportInventoryCsv: vi.fn(),
  },
}));

const ADMIN_USER = {
  id: 1,
  fullName: 'Marketplace Admin',
  email: 'admin@freshbulk.test',
  accountStatus: 'ACTIVE',
  passwordChangeRequired: false,
  roles: ['ADMIN'],
  permissions: [
    'MANAGE_USERS',
    'APPROVE_SUPPLIERS',
    'APPROVE_PRODUCTS',
    'MANAGE_PRODUCTS',
    'MANAGE_CATEGORIES',
    'MANAGE_INVENTORY',
    'UPDATE_PRICES',
    'MANAGE_BULK_PRICING',
    'RECORD_WASTAGE',
    'VIEW_INVENTORY_REPORTS',
  ],
};

describe('Phase 5 Product & Inventory Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage?.clear?.();
    globalThis.localStorage?.clear?.();
    closeTabCoordination();
    authService.refresh.mockRejectedValue(new Error('Guest session'));
    authService.getMe.mockRejectedValue(new Error('Guest session'));

    categoryService.getAdminCategories.mockResolvedValue([
      {
        id: 10,
        name: 'Fresh Vegetables',
        slug: 'fresh-vegetables',
        displayOrder: 1,
        active: true,
        totalProductCount: 3,
        activeProductCount: 2,
      },
    ]);
    categoryService.getCategories.mockResolvedValue([]);
    inventoryService.listApprovedSuppliers.mockResolvedValue([
      { id: 5, supplierName: 'Kaveri Farms' },
    ]);
    wishlistService.getWishlist.mockResolvedValue([]);
    wishlistService.getWishlistCount.mockResolvedValue(0);
  });

  it('renders product management queue and approves pending products', async () => {
    inventoryService.listManagedProducts.mockResolvedValue({
      content: [
        {
          id: 101,
          name: 'Country Tomato',
          sku: 'AWM-COU-0001',
          categoryName: 'Fresh Vegetables',
          supplierName: 'Kaveri Farms',
          baseUnit: 'KG',
          basePrice: 30.0,
          minimumOrderQuantity: 5,
          sellableStock: 100,
          lowStock: false,
          outOfStock: false,
          productStatus: 'PENDING_APPROVAL',
          images: [],
        },
      ],
      totalPages: 1,
      totalElements: 1,
    });
    inventoryService.approveProduct.mockResolvedValue({});

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <ProductManagementView
          scope="admin"
          addRoute="/admin/products/new"
          editRouteBuilder={(id) => `/admin/products/${id}/edit`}
        />
      </MemoryRouter>
    );

    expect(await screen.findAllByText('Country Tomato')).not.toHaveLength(0);
    expect(screen.getAllByText('AWM-COU-0001').length).toBeGreaterThan(0);

    const approveBtn = screen.getByRole('button', { name: /approve/i });
    await user.click(approveBtn);

    await waitFor(() => {
      expect(inventoryService.approveProduct).toHaveBeenCalledWith(101, {
        reason: 'Approved via product management',
        activateOnApproval: true,
      });
    });
  });

  it('updates daily price and shows live price difference', async () => {
    inventoryService.listManagedProducts.mockResolvedValue({
      content: [
        {
          id: 201,
          name: 'Red Onion',
          sku: 'AWM-RED-0001',
          baseUnit: 'KG',
          basePrice: 40.0,
          images: [],
        },
      ],
    });
    pricingService.updateProductPrice.mockResolvedValue({ currentPrice: 45.0 });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <DailyPriceManagementView scope="admin" />
      </MemoryRouter>
    );

    const priceInput = await screen.findByDisplayValue('40');
    await user.clear(priceInput);
    await user.type(priceInput, '45');

    expect(await screen.findByText(/\+₹5\.00/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^update$/i }));
    await waitFor(() => {
      expect(pricingService.updateProductPrice).toHaveBeenCalledWith('admin', 201, {
        newPrice: 45,
        reason: 'Daily Arun Wholesale Mandi price revision',
      });
    });
  });

  it('renders unit-separated stock summary cards on InventoryDashboardView', async () => {
    reportService.getInventoryDashboard.mockResolvedValue({
      totalProducts: 4,
      activeProducts: 3,
      pendingApprovalProducts: 1,
      lowStockCount: 1,
      outOfStockCount: 0,
      expiringSoonBatchCount: 2,
      expiredBatchCount: 0,
      totalInventoryValuation: 18500.0,
      totalWastageCostImpact: 240.0,
      stockByUnit: [
        { unit: 'KG', productCount: 3, totalSellableStock: 250, totalReservedStock: 0 },
        { unit: 'BAG', productCount: 1, totalSellableStock: 20, totalReservedStock: 0 },
      ],
      categoryDistribution: [{ categoryName: 'Fresh Vegetables', productCount: 4, activeProductCount: 3 }],
      wastageByReason: [{ reason: 'SPOILED', recordCount: 1, totalCostImpact: 240 }],
      recentMovements: [],
    });

    render(
      <MemoryRouter>
        <InventoryDashboardView scope="admin" />
      </MemoryRouter>
    );

    expect(await screen.findByText('Available Stock Grouped by Selling Unit')).toBeInTheDocument();
    expect(screen.getByText(/250 kg/i)).toBeInTheDocument();
    expect(screen.getByText(/20 bag/i)).toBeInTheDocument();
  });

  it('allows authorized Admin to access CategoryManagement route and create category', async () => {
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-admin-p5');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-admin-p5');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'admin-jwt',
        sessionId: 'sid-admin-p5',
        expiresIn: 900,
        user: ADMIN_USER,
      },
    });
    categoryService.createAdminCategory.mockResolvedValue({ id: 11, name: 'Exotic Herbs' });

    const user = userEvent.setup();
    render(
      <MemoryRouter initialEntries={['/admin/categories']}>
        <AuthProvider>
          <WishlistProvider>
            <CartProvider>
              <AppRoutes />
            </CartProvider>
          </WishlistProvider>
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Vegetable Category Management')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /new category/i }));
    expect(await screen.findByText('Create Vegetable Category')).toBeInTheDocument();
  });

  it('calls authoritative backend price-preview from ProductDetails page', async () => {
    productService.getProductBySlug.mockResolvedValue({
      id: 77,
      name: 'Fresh Okra',
      slug: 'fresh-okra',
      sku: 'AWM-OKR-0001',
      categoryName: 'Fresh Vegetables',
      categorySlug: 'fresh-vegetables',
      supplierName: 'Kaveri Farms',
      baseUnit: 'KG',
      basePrice: 35.0,
      minimumOrderQuantity: 5,
      quantityIncrement: 5,
      qualityGrade: 'GRADE_A',
      availableStock: 100,
      inStock: true,
      images: [],
      bulkPricingTiers: [{ id: 1, minimumQuantity: 50, pricePerUnit: 29.0, active: true }],
    });
    productService.getRelatedProducts.mockResolvedValue([]);
    productService.previewWholesalePrice.mockResolvedValue({
      productId: 77,
      quantity: 5,
      unit: 'KG',
      basePrice: 35.0,
      appliedUnitPrice: 35.0,
      totalPrice: 175.0,
      savings: 0,
      available: true,
      priceSourceLabel: 'Arun Wholesale Mandi price',
    });

    render(
      <MemoryRouter initialEntries={['/products/fresh-okra']}>
        <AuthProvider>
          <WishlistProvider>
            <CartProvider>
              <AppRoutes />
            </CartProvider>
          </WishlistProvider>
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByRole('heading', { name: 'Fresh Okra' })).toBeInTheDocument();
    await waitFor(() => {
      expect(productService.previewWholesalePrice).toHaveBeenCalledWith(
        77,
        { quantity: 5, unit: 'KG' },
        expect.anything()
      );
    });
  });
});
