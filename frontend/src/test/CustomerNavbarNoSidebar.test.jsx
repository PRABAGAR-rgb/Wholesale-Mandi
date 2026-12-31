import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, cleanup } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import '../i18n/i18n';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { userService } from '../services/userService';
import { profileService } from '../services/profileService';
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
    getCustomerDashboard: vi.fn(),
    getAdminDashboard: vi.fn(),
    getDeliveryDashboard: vi.fn(),
    getSupplierDashboard: vi.fn(),
    getNotifications: vi.fn().mockResolvedValue({ data: { content: [] } }),
    getUnreadNotificationCount: vi.fn().mockResolvedValue({ data: { unreadCount: 0 } }),
  },
}));

vi.mock('../services/profileService', () => ({
  profileService: {
    getProfile: vi.fn(),
    updateProfile: vi.fn(),
    getBusinessProfile: vi.fn(),
    updateBusinessProfile: vi.fn(),
  },
}));

vi.mock('../services/orderService', () => ({
  orderService: {
    getCustomerOrders: vi.fn().mockResolvedValue({ data: { content: [], totalPages: 0 } }),
    getMyOrders: vi.fn().mockResolvedValue({ content: [], totalPages: 0 }),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: { getCart: vi.fn().mockResolvedValue({ items: [] }) },
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn().mockResolvedValue({ content: [] }),
  getWishlistCount: vi.fn().mockResolvedValue(0),
}));

const CUSTOMER_USER = {
  id: 71,
  fullName: 'Priya Wholesale',
  email: 'priya@mandibuyer.test',
  profileImageUrl: null,
  roles: ['CUSTOMER'],
  permissions: [
    'VIEW_CATALOGUE',
    'MANAGE_OWN_WISHLIST',
    'MANAGE_OWN_CART',
    'VIEW_OWN_ORDERS',
    'MANAGE_OWN_PROFILE',
  ],
};

const DELIVERY_USER = {
  id: 72,
  fullName: 'Suresh Fleet',
  email: 'suresh@fleet.test',
  roles: ['DELIVERY_PARTNER'],
  permissions: ['MANAGE_OWN_PROFILE', 'VIEW_OWN_KYC', 'MANAGE_OWN_KYC'],
};

function renderWithUser(userObj, initialRoute) {
  setTabSessionId(`tab-cust-ui-${userObj.id}`);
  authService.refresh.mockResolvedValue({
    data: { accessToken: `tok-${userObj.id}`, sessionId: `tab-cust-ui-${userObj.id}`, user: userObj },
  });
  authService.getMe.mockResolvedValue({ data: { user: userObj } });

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

describe('Customer Navbar Profile Dropdown & Sidebar-Free Layout', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    userService.getCustomerDashboard.mockResolvedValue({
      data: {
        user: { fullName: 'Priya Wholesale', accountStatus: 'ACTIVE', emailVerified: true },
        businessProfile: { businessName: 'Priya Fresh Mart', businessType: 'SUPERMARKET' },
        savedAddressCount: 2,
        unreadNotifications: 1,
        activeOrdersCount: 1,
        totalOrdersCount: 4,
      },
    });
    profileService.getProfile.mockResolvedValue({
      data: {
        id: 71,
        fullName: 'Priya Wholesale',
        email: 'priya@mandibuyer.test',
        phoneNumber: '+919876543210',
        accountStatus: 'ACTIVE',
        phoneVerified: true,
        roles: ['CUSTOMER'],
      },
    });
    profileService.getBusinessProfile.mockResolvedValue({
      data: {
        profileCategory: 'CUSTOMER',
        businessName: 'Priya Fresh Mart',
        businessType: 'SUPERMARKET',
        verificationStatus: 'APPROVED',
      },
    });
    userService.getDeliveryDashboard.mockResolvedValue({
      data: {
        user: { fullName: 'Suresh Fleet' },
        deliveryProfile: { vehicleType: 'MINI_TRUCK', vehicleNumber: 'TN01CD5555', verificationStatus: 'APPROVED' },
      },
    });
  });

  it('removes left sidebar for CUSTOMER, shows navbar profile dropdown with all 9 options, navigates cleanly, and closes on outside click', async () => {
    const user = userEvent.setup();
    renderWithUser(CUSTOMER_USER, '/customer/dashboard');

    // Customer dashboard renders below main website navbar without any left Dashboard Sidebar
    expect(await screen.findByText(/Welcome, Priya Wholesale/i)).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: /Primary Navigation/i })).toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: /Dashboard Sidebar/i })).not.toBeInTheDocument();

    // Open top-right profile dropdown
    const trigger = screen.getByRole('button', { name: /Priya Wholesale profile menu/i });
    expect(trigger).toHaveAttribute('aria-expanded', 'false');
    await user.click(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'true');

    // Verify all 9 required options are displayed inside the dropdown
    expect(screen.getByRole('menuitem', { name: /My Dashboard/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /My Profile/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /My Orders/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /^Wishlist$/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /My Addresses/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Account Security/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Email Preferences/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Privacy & Data/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Logout/i })).toBeInTheDocument();

    // Clicking outside closes the dropdown cleanly
    await user.click(document.body);
    await waitFor(() => expect(trigger).toHaveAttribute('aria-expanded', 'false'));

    // Open again and select "My Profile" -> closes dropdown & renders Profile page below main navbar with no left sidebar
    await user.click(trigger);
    await user.click(screen.getByRole('menuitem', { name: /My Profile/i }));
    await waitFor(() => expect(trigger).toHaveAttribute('aria-expanded', 'false'));
    expect(await screen.findByRole('heading', { name: /^Personal Information$/i })).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: /Primary Navigation/i })).toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: /Dashboard Sidebar/i })).not.toBeInTheDocument();

    // Verify non-customer roles (e.g. DELIVERY_PARTNER) still keep their left Dashboard Sidebar intact
    cleanup();
    renderWithUser(DELIVERY_USER, '/delivery/dashboard');
    expect(await screen.findByText(/Welcome, Suresh Fleet/i)).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: /Dashboard Sidebar/i })).toBeInTheDocument();
  });
});
