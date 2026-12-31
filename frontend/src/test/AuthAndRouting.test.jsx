import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { CartProvider } from '../context/CartContext';
import { WishlistProvider } from '../context/WishlistContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { adminService } from '../services/adminService';
import { userService } from '../services/userService';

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
    getSessions: vi.fn(),
    revokeSession: vi.fn(),
    verifyEmail: vi.fn(),
    resendVerification: vi.fn(),
    forgotPassword: vi.fn(),
    resetPassword: vi.fn(),
    changePassword: vi.fn(),
  },
}));

vi.mock('../services/userService', () => ({
  userService: {
    getCurrentUser: vi.fn(),
    getCustomerDashboard: vi.fn(),
    getSupplierDashboard: vi.fn(),
    getDeliveryDashboard: vi.fn(),
    getNotifications: vi.fn().mockResolvedValue({ data: { content: [] } }),
    getUnreadNotificationCount: vi.fn().mockResolvedValue({ data: { unreadCount: 0 } }),
    markNotificationRead: vi.fn(),
    markAllNotificationsRead: vi.fn(),
  },
}));

vi.mock('../services/adminService', () => ({
  adminService: {
    getAdminDashboard: vi.fn(),
    getUsers: vi.fn(),
    updateUserStatus: vi.fn(),
    getPendingSuppliers: vi.fn(),
    approveSupplier: vi.fn(),
    rejectSupplier: vi.fn(),
    getPendingDeliveryPartners: vi.fn(),
    approveDeliveryPartner: vi.fn(),
    rejectDeliveryPartner: vi.fn(),
    getSuperAdminDashboard: vi.fn(),
    listAdmins: vi.fn(),
    inviteAdmin: vi.fn(),
    updateAdminStatus: vi.fn(),
    getAuditLogs: vi.fn(),
  },
}));

vi.mock('../services/categoryService', () => ({
  getCategories: vi.fn().mockResolvedValue([]),
  getCategoryBySlug: vi.fn(),
}));

vi.mock('../services/productService', () => ({
  getProducts: vi.fn().mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 }),
  getFeaturedProducts: vi.fn().mockResolvedValue([]),
  getProductBySlug: vi.fn(),
  getRelatedProducts: vi.fn().mockResolvedValue([]),
  getBulkPricing: vi.fn().mockResolvedValue([]),
  getSearchSuggestions: vi.fn().mockResolvedValue({ query: '', products: [], categories: [] }),
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn().mockResolvedValue({ content: [] }),
  getWishlistCount: vi.fn().mockResolvedValue(0),
  addWishlistItem: vi.fn(),
  removeWishlistItem: vi.fn(),
}));

vi.mock('../services/sessionService', () => ({
  sessionService: {
    getSessions: vi.fn().mockResolvedValue({ data: [] }),
    revokeSession: vi.fn(),
    adminRevokeSession: vi.fn(),
  },
}));

function renderApp(initialEntries = ['/']) {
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

describe('FreshBulk Phase 3 Authentication, RBAC & Navigation', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage.clear();
    authService.refresh.mockRejectedValue(new Error('No refresh session'));
  });

  it('validates login form, toggles password visibility, and redirects customer on success', async () => {
    const user = userEvent.setup();
    authService.login.mockResolvedValue({
      data: {
        accessToken: 'jwt-token',
        sessionId: 'sid-customer-1',
        expiresIn: 900,
        user: {
          id: 1,
          fullName: 'Arun Buyer',
          email: 'arun@hotel.com',
          roles: ['CUSTOMER'],
          permissions: ['VIEW_CATALOGUE', 'MANAGE_OWN_WISHLIST', 'MANAGE_OWN_CART', 'MANAGE_OWN_PROFILE'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    userService.getCustomerDashboard.mockResolvedValue({
      data: {
        user: { fullName: 'Arun Buyer', accountStatus: 'ACTIVE', emailVerified: true },
        businessProfile: { businessName: 'Arun Hotel', businessType: 'HOTEL' },
        savedAddressCount: 2,
        unreadNotifications: 0,
      },
    });

    renderApp(['/login']);

    await screen.findByRole('heading', { name: /Welcome Back/i });

    // Submit empty -> validation errors
    await user.click(screen.getByRole('button', { name: /Sign In/i }));
    expect(await screen.findByText(/valid email address/i)).toBeInTheDocument();
    expect(screen.getByText(/Password is required/i)).toBeInTheDocument();

    // Password visibility toggle
    const pwdInput = screen.getByLabelText('Password');
    expect(pwdInput).toHaveAttribute('type', 'password');
    await user.click(screen.getByRole('button', { name: /Show Password/i }));
    expect(pwdInput).toHaveAttribute('type', 'text');

    // Successful login redirects to Customer Dashboard
    await user.type(screen.getByLabelText(/Email Address/i), 'arun@hotel.com');
    await user.type(pwdInput, 'StrongPass123456!');
    await user.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(await screen.findByText(/Welcome, Arun Buyer/i)).toBeInTheDocument();
  });

  it('shows three account registration cards without Admin or Super Admin options', async () => {
    renderApp(['/register']);

    expect(await screen.findByText(/Buy Vegetables/i)).toBeInTheDocument();
    expect(screen.getByText(/Sell Vegetables/i)).toBeInTheDocument();
    expect(screen.getByText(/Deliver Orders/i)).toBeInTheDocument();
    expect(screen.queryByText(/Register as Admin/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Super Admin/i)).not.toBeInTheDocument();
  });

  it('navigates customer multi-step registration and enforces step validation', async () => {
    const user = userEvent.setup();
    renderApp(['/register/customer']);

    await screen.findByRole('heading', { name: /Register as a Wholesale Buyer/i });
    await user.click(screen.getByRole('button', { name: /^Next$/i }));
    expect(await screen.findByText(/Full name is required/i)).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Full Name/i), 'Meena Store');
    await user.type(screen.getByLabelText(/Email Address/i), 'meena@store.com');
    await user.type(screen.getByLabelText(/Phone Number/i), '+919876543210');
    await user.click(screen.getByRole('button', { name: /^Next$/i }));

    expect(await screen.findByLabelText(/Business Name/i)).toBeInTheDocument();
  });

  it('redirects unauthenticated users from protected route to login and unauthorized roles to /unauthorized', async () => {
    renderApp(['/customer/dashboard']);
    expect(await screen.findByRole('heading', { name: /Welcome Back/i })).toBeInTheDocument();

    // Restore session as CUSTOMER in current tab and navigate to Admin route -> /unauthorized
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-test-1');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-cust-5');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'jwt-cust',
        sessionId: 'sid-cust-5',
        user: {
          id: 5,
          fullName: 'Cust User',
          email: 'cust@freshbulk.com',
          roles: ['CUSTOMER'],
          permissions: ['VIEW_CATALOGUE', 'MANAGE_OWN_WISHLIST', 'MANAGE_OWN_CART', 'MANAGE_OWN_PROFILE'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    renderApp(['/admin/dashboard']);
    expect(await screen.findByText(/You Do Not Have Permission/i)).toBeInTheDocument();
  });

  it('supports mobile menu toggle and logout from authenticated navbar', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-test-2');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-cust-arun');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'jwt-cust',
        sessionId: 'sid-cust-arun',
        user: {
          id: 5,
          fullName: 'Arun Mandi',
          email: 'arun@freshbulk.com',
          roles: ['CUSTOMER'],
          permissions: ['VIEW_CATALOGUE', 'MANAGE_OWN_WISHLIST', 'MANAGE_OWN_CART', 'MANAGE_OWN_PROFILE'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    authService.logout.mockResolvedValue({ success: true });

    renderApp(['/']);
    await waitFor(() => {
      expect(screen.getByText('Arun Mandi')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Open navigation menu/i }));
    expect(screen.getByRole('button', { name: /Close navigation menu/i })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Logout/i }));

    await waitFor(() => {
      expect(authService.logout).toHaveBeenCalled();
    });
  });

  it('renders supplier approvals workflow for ADMIN users', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-test-3');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-admin-ops');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'jwt-admin',
        sessionId: 'sid-admin-ops',
        user: {
          id: 2,
          fullName: 'Admin Ops',
          email: 'admin@freshbulk.com',
          roles: ['ADMIN'],
          permissions: ['MANAGE_USERS', 'APPROVE_SUPPLIERS', 'VIEW_PLATFORM_REPORTS'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    adminService.getPendingSuppliers.mockResolvedValue({
      data: {
        content: [
          {
            id: 11,
            fullName: 'Kisan Agro',
            email: 'kisan@farm.com',
            phoneNumber: '+919800001111',
            supplierName: 'Kisan Fresh Produce',
            description: 'Direct mandi carrots and tomatoes.',
            emailVerified: true,
          },
        ],
      },
    });
    adminService.approveSupplier.mockResolvedValue({ data: { verificationStatus: 'APPROVED' } });

    renderApp(['/admin/suppliers']);
    expect(await screen.findByText('Kisan Fresh Produce')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Approve/i }));
    await waitFor(() => {
      expect(adminService.approveSupplier).toHaveBeenCalledWith(11, 'Approved by administrator');
    });
  });

  it('displays distinct backend validation and network errors on customer registration submit', async () => {
    const user = userEvent.setup();
    authService.registerCustomer.mockRejectedValueOnce({
      isNetworkError: true,
      errorType: 'NETWORK_OR_CORS',
      status: null,
      message: 'Unable to reach the FreshBulk backend server (http://localhost:8080/api/v1). Verify the Spring Boot backend is running on port 8080.',
    });

    renderApp(['/register/customer']);
    const fullNameInput = await screen.findByLabelText(/Full Name/i);
    await user.type(fullNameInput, 'Arun Kumar');
    await user.type(screen.getByLabelText(/Email Address/i), 'arun@mandi.com');
    await user.type(screen.getByLabelText(/Phone Number/i), '+91 98765 43210');
    await user.click(screen.getByRole('button', { name: /^Next$/i }));

    await user.type(screen.getByLabelText(/Business Name/i), 'Arun Wholesale');
    await user.click(screen.getByRole('button', { name: /^Next$/i }));

    await user.type(screen.getByLabelText('Password (min 12 characters)'), 'StrongPass123456!');
    await user.type(screen.getByLabelText('Confirm Password'), 'StrongPass123456!');
    await user.click(screen.getByRole('button', { name: /^Next$/i }));

    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: /Submit Registration/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Verify the Spring Boot backend is running on port 8080/i);
    expect(authService.registerCustomer).toHaveBeenCalledWith(
      expect.objectContaining({
        phoneNumber: '+919876543210',
        email: 'arun@mandi.com',
      })
    );
  });
});
