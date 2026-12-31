import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import '../i18n/i18n';
import i18n, { changeAppLanguage } from '../i18n/i18n';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { systemService } from '../services/systemService';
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

vi.mock('../services/systemService', () => ({
  systemService: {
    getPublicMaintenanceStatus: vi.fn(),
    getPublicBusinessInfo: vi.fn(),
    getSystemOverview: vi.fn(),
    toggleMaintenance: vi.fn(),
    getMfaStatus: vi.fn(),
    enrollMfa: vi.fn(),
    confirmMfa: vi.fn(),
    disableMfa: vi.fn(),
    exportPersonalData: vi.fn(),
    getMyPrivacyRequests: vi.fn(),
    submitPrivacyRequest: vi.fn(),
    getAdminPrivacyRequests: vi.fn(),
    processAdminPrivacyRequest: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: { getCart: vi.fn() },
}));
vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
}));

const SUPER_ADMIN_USER = {
  id: 1,
  fullName: 'Arun SuperAdmin',
  email: 'super10@freshbulk.test',
  roles: ['SUPER_ADMIN'],
  permissions: ['MANAGE_BUSINESS_SETTINGS', 'MANAGE_OWN_PROFILE'],
};

const CUSTOMER_USER = {
  id: 25,
  fullName: 'Buyer Ten',
  email: 'buyer10@freshbulk.test',
  roles: ['CUSTOMER'],
  permissions: ['VIEW_CATALOGUE', 'MANAGE_OWN_PROFILE'],
};

function renderApp(user, route) {
  setTabSessionId('test-tab-phase10');
  authService.refresh.mockResolvedValue({
    data: { accessToken: 'jwt-p10', sessionId: 'test-tab-phase10', user },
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

describe('Phase 10 Production Hardening, i18n, Privacy, Policies & System Console', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    cartService.getCart.mockResolvedValue({ items: [], estimatedTotal: 0 });
    wishlistService.getWishlist.mockResolvedValue({ items: [] });
  });

  it('switches language cleanly across English, Tamil, and Hindi', async () => {
    changeAppLanguage('ta');
    expect(i18n.language).toBe('ta');
    expect(i18n.t('nav.products')).toBe('காய்கறிகள்');

    changeAppLanguage('hi');
    expect(i18n.language).toBe('hi');
    expect(i18n.t('nav.products')).toBe('सब्ज़ियाँ');

    changeAppLanguage('en');
    expect(i18n.t('nav.products')).toBe('Vegetables');
  });

  it('renders legal policy templates and 503 Maintenance error page cleanly', async () => {
    renderApp(null, '/shipping-policy');
    await waitFor(() => expect(screen.getByText('Shipping & Delivery Policy')).toBeInTheDocument());

    renderApp(null, '/maintenance');
    await waitFor(() => expect(screen.getByText('Scheduled Maintenance')).toBeInTheDocument());
  });

  it('renders user privacy data export & request submission', async () => {
    systemService.getMyPrivacyRequests.mockResolvedValue([]);
    systemService.exportPersonalData.mockResolvedValue({
      account: { fullName: 'Buyer Ten', email: 'buyer10@freshbulk.test' },
    });

    renderApp(CUSTOMER_USER, '/account/privacy');
    await waitFor(() => expect(screen.getByText('Download My Account Data')).toBeInTheDocument());

    await userEvent.click(screen.getByRole('button', { name: /Export JSON Snapshot/i }));
    await waitFor(() => expect(systemService.exportPersonalData).toHaveBeenCalled());
  });

  it('renders Super Admin System Health, Maintenance Mode & MFA console', async () => {
    systemService.getSystemOverview.mockResolvedValue({
      applicationVersion: '1.0.0',
      activeProfile: 'prod',
      uptimeSeconds: 120,
      jvmMemoryUsedMb: 210,
      jvmMemoryMaxMb: 1024,
      availableProcessors: 8,
      diskFreeGb: 50,
      hikariPool: { activeConnections: 1, totalConnections: 10 },
      activeAuthSessions: 3,
      pendingOrFailedEmails: 0,
      totalWebhookEventsRecorded: 2,
      maintenanceMode: false,
    });
    systemService.getMfaStatus.mockResolvedValue({ mfaEnabled: false, remainingRecoveryCodes: 0 });
    systemService.getAdminPrivacyRequests.mockResolvedValue([]);

    renderApp(SUPER_ADMIN_USER, '/super-admin/system-health');
    await waitFor(() => expect(screen.getByText('Maintenance Mode Control')).toBeInTheDocument());
    expect(screen.getByText('v1.0.0')).toBeInTheDocument();
  });
});
