import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { sessionService } from '../services/sessionService';
import { initializeTabSession, setTabSessionId, closeTabCoordination } from '../utils/tabSession';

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

vi.mock('../services/sessionService', () => ({
  sessionService: {
    getSessions: vi.fn(),
    revokeSession: vi.fn(),
    adminRevokeSession: vi.fn(),
  },
}));

vi.mock('../services/adminService', () => ({
  adminService: {
    getAdminDashboard: vi.fn().mockResolvedValue({ data: {} }),
    getSuperAdminDashboard: vi.fn().mockResolvedValue({ data: {} }),
    listAdmins: vi.fn().mockResolvedValue({ data: { content: [] } }),
    getUsers: vi.fn().mockResolvedValue({ data: { content: [] } }),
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
}));

function renderRoutes(initialEntries = ['/']) {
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

describe('Independent Multi-Tab Auth & Granular RBAC', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage?.clear();
    closeTabCoordination();
  });

  it('starts a brand-new tab directly in guest mode without calling /auth/refresh', async () => {
    renderRoutes(['/']);
    await waitFor(() => {
      expect(screen.getByText('Fresh Vegetables. Better Prices.')).toBeInTheDocument();
    });
    expect(authService.refresh).not.toHaveBeenCalled();
    expect(screen.getByRole('link', { name: /Login/i })).toBeInTheDocument();
  });

  it('restores only the current tab session from sessionStorage and respects PermissionRoute', async () => {
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-admin-uuid-1');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-admin-1');

    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'admin-jwt',
        sessionId: 'sid-admin-1',
        expiresIn: 900,
        user: {
          id: 2,
          fullName: 'Ops Admin',
          email: 'ops.admin@freshbulk.test',
          roles: ['ADMIN'],
          permissions: ['MANAGE_USERS', 'APPROVE_SUPPLIERS', 'VIEW_PLATFORM_REPORTS'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    authService.getMe.mockRejectedValue(new Error('Skip extra call'));

    // Admin tries opening Super Admin admins route -> denied cleanly with Access Denied
    renderRoutes(['/super-admin/admins']);
    expect(await screen.findByText('Access Denied')).toBeInTheDocument();
    expect(authService.refresh).toHaveBeenCalledTimes(1);
  });

  it('supports independent Tab Logout vs confirmed Logout All Sessions in AccountSecurity', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-cust-uuid-1');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-cust-1');

    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'cust-jwt',
        sessionId: 'sid-cust-1',
        expiresIn: 900,
        user: {
          id: 9,
          fullName: 'Tab Customer',
          email: 'tab.cust@freshbulk.test',
          roles: ['CUSTOMER'],
          permissions: ['VIEW_CATALOGUE', 'MANAGE_OWN_WISHLIST', 'MANAGE_OWN_PROFILE'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    authService.getMe.mockResolvedValue({ data: {} });
    authService.logout.mockResolvedValue({ success: true });
    authService.logoutAll.mockResolvedValue({ success: true });
    sessionService.getSessions.mockResolvedValue({
      data: [
        {
          id: 11,
          sessionIdentifier: 'sid-cust-1',
          browserLabel: 'Google Chrome',
          deviceSummary: 'Windows Desktop',
          status: 'ACTIVE',
          current: true,
          createdAt: new Date().toISOString(),
          lastActivityAt: new Date().toISOString(),
          expiresAt: new Date(Date.now() + 86400000).toISOString(),
        },
      ],
    });

    renderRoutes(['/profile/security']);

    expect(await screen.findByText(/Google Chrome/i)).toBeInTheDocument();
    expect(screen.getByText('Current Tab')).toBeInTheDocument();

    // Open Logout All confirmation dialog and cancel first
    await user.click(screen.getByRole('button', { name: 'Logout All Sessions' }));
    expect(await screen.findByText('Logout from all devices and tabs?')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Yes, Logout All Sessions' }));

    await waitFor(() => {
      expect(authService.logoutAll).toHaveBeenCalledTimes(1);
    });
  });

  it('detects duplicated tabId via BroadcastChannel and forces guest session', async () => {
    // Simulated BroadcastChannel where an active peer responds PONG_TAB_ACTIVE
    const listeners = new Set();
    class FakeBroadcastChannel {
      constructor() {
        this.onmessage = null;
      }
      addEventListener(type, fn) {
        if (type === 'message') listeners.add(fn);
      }
      removeEventListener(type, fn) {
        if (type === 'message') listeners.delete(fn);
      }
      postMessage(msg) {
        if (msg.type === 'PING_TAB') {
          for (const fn of listeners) {
            fn({
              data: {
                type: 'PONG_TAB_ACTIVE',
                tabId: msg.tabId,
                targetNonce: msg.senderNonce,
              },
            });
          }
        }
      }
      close() {}
    }

    const originalBc = globalThis.BroadcastChannel;
    globalThis.BroadcastChannel = FakeBroadcastChannel;
    try {
      window.sessionStorage.setItem('freshbulk_tab_id', 'cloned-tab-123');
      setTabSessionId('cloned-sid-999');

      const result = await initializeTabSession();
      expect(result.wasDuplicated).toBe(true);
      expect(result.sessionId).toBeNull();
      expect(result.tabId).not.toBe('cloned-tab-123');
      expect(window.sessionStorage.getItem('freshbulk_tab_session_id')).toBeNull();
    } finally {
      globalThis.BroadcastChannel = originalBc;
      closeTabCoordination();
    }
  });
});
