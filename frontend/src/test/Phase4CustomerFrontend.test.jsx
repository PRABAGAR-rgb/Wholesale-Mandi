import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import * as categoryService from '../services/categoryService';
import * as productService from '../services/productService';
import * as wishlistService from '../services/wishlistService';
import * as marketPriceService from '../services/marketPriceService';
import { calculateWholesaleEstimate } from '../utils/priceCalculator';
import { validateWholesaleQuantity } from '../utils/quantityValidator';

vi.mock('../services/authService', () => ({
  authService: {
    login: vi.fn(),
    refresh: vi.fn(),
    getMe: vi.fn(),
    logout: vi.fn(),
    logoutAll: vi.fn(),
    registerCustomer: vi.fn(),
    registerSupplier: vi.fn(),
    registerDeliveryPartner: vi.fn(),
  },
}));

vi.mock('../services/categoryService', () => ({
  getCategories: vi.fn(),
  getCategoryBySlug: vi.fn(),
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

vi.mock('../services/marketPriceService', () => ({
  getTodayPrices: vi.fn(),
  getProductPriceHistory: vi.fn(),
}));

const SAMPLE_CATEGORIES = [
  {
    id: 1,
    name: 'Root Vegetables',
    slug: 'root-vegetables',
    description: 'Onions, potatoes, and carrots.',
    imageUrl: '/assets/categories/root-vegetables.svg',
    productCount: 5,
    subcategories: [],
  },
];

const TOMATO_DETAIL = {
  id: 101,
  name: 'Fresh Red Tomato',
  slug: 'fresh-red-tomato',
  sku: 'FB-TOM-01',
  shortDescription: 'Graded red wholesale tomatoes.',
  description: 'Sorted wholesale tomatoes ideal for commercial kitchens.',
  categoryId: 1,
  categoryName: 'Root Vegetables',
  categorySlug: 'root-vegetables',
  supplierId: 10,
  supplierName: 'Green Valley Wholesale',
  farmName: 'Nashik Agro Farm',
  baseUnit: 'KG',
  basePrice: 30,
  minimumOrderQuantity: 10,
  quantityIncrement: 5,
  qualityGrade: 'GRADE_A',
  originLocation: 'Nashik, Maharashtra',
  organic: false,
  featured: true,
  availableStock: 120,
  inStock: true,
  images: [{ id: 1, imageUrl: '/assets/products/demo-tomato.svg', altText: 'Tomato', primary: true }],
  bulkPricingTiers: [
    { id: 1, minimumQuantity: 10, maximumQuantity: 24.999, pricePerUnit: 30, active: true },
    { id: 2, minimumQuantity: 25, maximumQuantity: 49.999, pricePerUnit: 27, active: true },
    { id: 3, minimumQuantity: 50, maximumQuantity: null, pricePerUnit: 24, active: true },
  ],
  priceSourceLabel: 'FreshBulk catalogue price',
};

function createMemoryStorage() {
  let store = new Map();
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

function renderWithProviders(initialEntries = ['/']) {
  globalThis.localStorage.clear();
  return render(
    <MemoryRouter initialEntries={initialEntries}>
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

describe('Phase 4 Wholesale Pricing & Quantity Utilities', () => {
  it('validates minimum order, increment steps, and available stock cleanly', () => {
    expect(
      validateWholesaleQuantity({
        quantity: 5,
        minimumOrderQuantity: 10,
        quantityIncrement: 5,
        availableStock: 100,
      }).valid
    ).toBe(false);

    expect(
      validateWholesaleQuantity({
        quantity: 12,
        minimumOrderQuantity: 10,
        quantityIncrement: 5,
        availableStock: 100,
      }).valid
    ).toBe(false);

    expect(
      validateWholesaleQuantity({
        quantity: 25,
        minimumOrderQuantity: 10,
        quantityIncrement: 5,
        availableStock: 100,
      }).valid
    ).toBe(true);
  });

  it('computes decimal-safe wholesale estimate and bulk savings', () => {
    const res = calculateWholesaleEstimate({
      quantity: 50,
      basePrice: 30,
      bulkPricingTiers: TOMATO_DETAIL.bulkPricingTiers,
    });
    expect(res.applicableUnitPrice).toBe(24);
    expect(res.estimatedSubtotal).toBe(1200);
    expect(res.estimatedSavings).toBe(300);
  });
});

describe('Phase 4 Customer Storefront Pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    authService.refresh.mockRejectedValue(new Error('Guest session'));
    categoryService.getCategories.mockResolvedValue(SAMPLE_CATEGORIES);
    productService.getFeaturedProducts.mockResolvedValue([
      {
        ...TOMATO_DETAIL,
        primaryImageUrl: '/assets/products/demo-tomato.svg',
        bulkPricingAvailable: true,
        lowestBulkPrice: 24,
      },
    ]);
    productService.getProducts.mockResolvedValue({
      content: [
        {
          ...TOMATO_DETAIL,
          primaryImageUrl: '/assets/products/demo-tomato.svg',
          bulkPricingAvailable: true,
          lowestBulkPrice: 24,
        },
      ],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
    });
    productService.getSearchSuggestions.mockResolvedValue({ query: '', products: [], categories: [] });
  });

  it('renders homepage categories and featured produce from backend API', async () => {
    renderWithProviders(['/']);
    expect(await screen.findByText('Fresh Vegetables. Better Prices.')).toBeInTheDocument();
    expect(await screen.findAllByText('Root Vegetables')).not.toHaveLength(0);
    expect(await screen.findAllByText('Fresh Red Tomato')).not.toHaveLength(0);
  });

  it('displays explicit error state on homepage when backend catalogue fails', async () => {
    productService.getFeaturedProducts.mockRejectedValue({
      message: 'Unable to reach FreshBulk API',
    });

    renderWithProviders(['/']);
    expect(await screen.findByText('Could not load featured vegetables')).toBeInTheDocument();
    expect(screen.getByText('Unable to reach FreshBulk API')).toBeInTheDocument();
  });

  it('renders product details, bulk pricing preview, and updates Cart Preview cleanly', async () => {
    const user = userEvent.setup();
    productService.getProductBySlug.mockResolvedValue(TOMATO_DETAIL);
    productService.getRelatedProducts.mockResolvedValue([]);

    renderWithProviders(['/products/fresh-red-tomato']);

    expect(await screen.findByRole('heading', { name: 'Fresh Red Tomato' })).toBeInTheDocument();
    expect(screen.getByText('Wholesale Bulk Pricing Tiers')).toBeInTheDocument();

    const addBtn = screen.getByRole('button', { name: /Add to Cart Preview/i });
    await user.click(addBtn);

    expect(await screen.findByText(/updated in cart preview/i)).toBeInTheDocument();

    const cartLink = screen.getByRole('link', { name: 'View Cart Preview' });
    await user.click(cartLink);

    expect(
      await screen.findByText(/Cart preview — final prices, availability and delivery charges will be confirmed/i)
    ).toBeInTheDocument();
  });

  it('renders Market Prices page with explicit demonstration data notice', async () => {
    marketPriceService.getTodayPrices.mockResolvedValue([
      {
        productId: 101,
        productName: 'Fresh Red Tomato',
        slug: 'fresh-red-tomato',
        categoryName: 'Root Vegetables',
        supplierName: 'Green Valley Wholesale',
        unit: 'KG',
        currentPrice: 30,
        previousPrice: 26,
        priceChange: 4,
        priceChangePercent: 15.38,
        trend: 'UP',
        lastUpdatedAt: new Date().toISOString(),
        demonstrationData: true,
      },
    ]);
    marketPriceService.getProductPriceHistory.mockResolvedValue([]);

    renderWithProviders(['/market-prices']);
    expect(await screen.findByText('FreshBulk Catalogue Prices & Trends')).toBeInTheDocument();
    expect(await screen.findByText(/Data Source Notice:/i)).toBeInTheDocument();
    expect(await screen.findByText('Fresh Red Tomato')).toBeInTheDocument();
  });

  it('prompts guest users to sign in when opening Wishlist page', async () => {
    wishlistService.getWishlist.mockResolvedValue({ content: [] });
    wishlistService.getWishlistCount.mockResolvedValue(0);

    renderWithProviders(['/wishlist']);
    expect(await screen.findByText('Sign in to view your saved wholesale wishlist')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Sign In as Customer/i })).toBeInTheDocument();
  });

  it('shows helpful empty state on Search Results when no vegetables match', async () => {
    productService.getProducts.mockResolvedValue({
      content: [],
      page: 0,
      size: 12,
      totalElements: 0,
      totalPages: 0,
    });

    renderWithProviders(['/search?q=dragonfruit']);
    await waitFor(() => {
      expect(
        screen.getByText('No vegetables found. Try another search or browse our categories.')
      ).toBeInTheDocument();
    });
  });
});
