import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import { authService } from '../services/authService';
import { emailService } from '../services/emailService';
import { passwordResetService } from '../services/passwordResetService';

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

vi.mock('../services/emailService', () => ({
  emailService: {
    verifyOtp: vi.fn(),
    resendOtp: vi.fn(),
    getNotificationPreferences: vi.fn(),
    updateNotificationPreferences: vi.fn(),
    changeAccountPassword: vi.fn(),
    getEmailStatus: vi.fn(),
    testSmtpConnection: vi.fn(),
    getEmailStatistics: vi.fn(),
    getEmailLogs: vi.fn(),
    sendTestEmail: vi.fn(),
    retryEmailLog: vi.fn(),
  },
}));

vi.mock('../services/passwordResetService', () => ({
  passwordResetService: {
    requestResetOtp: vi.fn(),
    verifyResetOtp: vi.fn(),
    resetPassword: vi.fn(),
    validateInvitation: vi.fn(),
    acceptInvitation: vi.fn(),
  },
}));

vi.mock('../services/userService', () => ({
  userService: {
    getCurrentUser: vi.fn(),
    getCustomerDashboard: vi.fn(),
    getNotifications: vi.fn().mockResolvedValue({ data: { content: [] } }),
    getUnreadNotificationCount: vi.fn().mockResolvedValue({ data: { unreadCount: 0 } }),
  },
}));

vi.mock('../services/categoryService', () => ({
  getCategories: vi.fn().mockResolvedValue([]),
}));

vi.mock('../services/productService', () => ({
  getProducts: vi.fn().mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 }),
  getFeaturedProducts: vi.fn().mockResolvedValue([]),
  getSearchSuggestions: vi.fn().mockResolvedValue({ query: '', products: [], categories: [] }),
}));

vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn().mockResolvedValue({ content: [] }),
  getWishlistCount: vi.fn().mockResolvedValue(0),
}));

function renderApp(initialEntries) {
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

describe('Complete Email Service Frontend Workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage.clear();
    authService.refresh.mockRejectedValue(new Error('No tab session'));
  });

  it('supports OTP verification paste, invalid/expired OTP errors, resend cooldown, and success', async () => {
    const user = userEvent.setup();
    emailService.verifyOtp
      .mockRejectedValueOnce({ message: 'Incorrect verification OTP. Remaining attempts: 4' })
      .mockRejectedValueOnce({ message: 'Verification OTP has expired. Please request a new code.' })
      .mockResolvedValueOnce({ data: { accountStatus: 'ACTIVE' } });
    emailService.resendOtp.mockResolvedValue({ message: 'Fresh verification OTP queued.' });

    renderApp(['/verify-email?email=buyer@hotel.com&sent=1']);

    expect(await screen.findByRole('heading', { name: /Verify Your Email/i })).toBeInTheDocument();
    expect(screen.getByText(/bu\*\*\*@hotel\.com/i)).toBeInTheDocument();

    // Resend button starts with 60s countdown active
    expect(screen.getByRole('button', { name: /Resend OTP \(/i })).toBeDisabled();

    // Paste 6 digits into first OTP digit box
    const digit1 = screen.getByLabelText(/Digit 1 of 6/i);
    await user.click(digit1);
    await user.paste('123456');

    await user.click(screen.getByRole('button', { name: /^Verify Email$/i }));
    expect(await screen.findByText(/Incorrect verification OTP/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^Verify Email$/i }));
    expect(await screen.findByText(/Verification OTP has expired/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^Verify Email$/i }));
    expect(await screen.findByText(/Email verified successfully!/i)).toBeInTheDocument();
    expect(emailService.verifyOtp).toHaveBeenLastCalledWith({ email: 'buyer@hotel.com', otp: '123456' });
  });

  it('completes 3-step forgot password OTP workflow without storing resetToken in localStorage', async () => {
    const user = userEvent.setup();
    passwordResetService.requestResetOtp.mockResolvedValue({
      message: 'If an eligible account exists for this email address, password reset instructions will be sent.',
    });
    passwordResetService.verifyResetOtp.mockResolvedValue({
      data: { resetToken: 'mem-only-reset-token-123' },
    });
    passwordResetService.resetPassword.mockResolvedValue({ message: 'Password updated successfully.' });

    renderApp(['/forgot-password']);

    // Step 1
    await user.type(await screen.findByLabelText(/Registered Email/i), 'buyer@hotel.com');
    await user.click(screen.getByRole('button', { name: /Send Reset OTP/i }));

    // Step 2
    expect(await screen.findByRole('heading', { name: /Verify Reset OTP/i })).toBeInTheDocument();
    await user.click(screen.getByLabelText(/Digit 1 of 6/i));
    await user.paste('654321');
    await user.click(screen.getByRole('button', { name: /Continue to New Password/i }));

    // Step 3
    expect(await screen.findByRole('heading', { name: /Create New Password/i })).toBeInTheDocument();
    expect(window.localStorage?.getItem?.('resetToken') ?? null).toBeNull();

    await user.type(
      screen.getByLabelText(/New Password \(min 12 characters\)/i, { selector: 'input' }),
      'StrongFreshBulk2026!'
    );
    await user.type(
      screen.getByLabelText(/Confirm New Password/i, { selector: 'input' }),
      'StrongFreshBulk2026!'
    );
    await user.click(screen.getByRole('button', { name: /Update Password/i }));

    expect(await screen.findByText(/password has been updated/i)).toBeInTheDocument();
    expect(passwordResetService.resetPassword).toHaveBeenCalledWith(
      expect.objectContaining({
        resetToken: 'mem-only-reset-token-123',
        newPassword: 'StrongFreshBulk2026!',
      })
    );
  });

  it('loads and saves user email notification preferences', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-pref-1');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-pref-1');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'jwt-cust',
        sessionId: 'sid-pref-1',
        user: {
          id: 10,
          fullName: 'Buyer Pref',
          email: 'pref@freshbulk.com',
          roles: ['CUSTOMER'],
          permissions: ['MANAGE_OWN_PROFILE', 'VIEW_CATALOGUE'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    emailService.getNotificationPreferences.mockResolvedValue({
      data: {
        loginAlertEnabled: true,
        promotionalEmailEnabled: false,
        marketPriceAlertEnabled: false,
        productAvailabilityAlertEnabled: false,
      },
    });
    emailService.updateNotificationPreferences.mockResolvedValue({
      data: {
        loginAlertEnabled: false,
        promotionalEmailEnabled: true,
        marketPriceAlertEnabled: false,
        productAvailabilityAlertEnabled: false,
      },
    });

    renderApp(['/account/notifications']);

    expect(await screen.findByRole('heading', { name: /Email Notification Preferences/i })).toBeInTheDocument();
    const loginToggle = await screen.findByLabelText(/New Login Security Alerts/i);
    const promoToggle = screen.getByLabelText(/Promotional Wholesale Emails/i);
    expect(loginToggle).toBeChecked();
    expect(promoToggle).not.toBeChecked();

    await user.click(loginToggle);
    await user.click(promoToggle);
    await user.click(screen.getByRole('button', { name: /Save Preferences/i }));

    expect(await screen.findByText(/Email notification preferences saved/i)).toBeInTheDocument();
    expect(emailService.updateNotificationPreferences).toHaveBeenCalledWith(
      expect.objectContaining({ loginAlertEnabled: false, promotionalEmailEnabled: true })
    );
  });

  it('blocks non-Super-Admin access to Super Admin email dashboard', async () => {
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-admin-denied');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-admin-denied');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'jwt-admin',
        sessionId: 'sid-admin-denied',
        user: {
          id: 2,
          fullName: 'Normal Admin',
          email: 'admin@freshbulk.com',
          roles: ['ADMIN'],
          permissions: ['MANAGE_USERS', 'VIEW_PLATFORM_REPORTS'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });

    renderApp(['/super-admin/email-service']);
    expect(await screen.findByText(/Access Denied/i)).toBeInTheDocument();
  });

  it('renders Super Admin email dashboard & logs and retries failed emails', async () => {
    const user = userEvent.setup();
    window.sessionStorage.setItem('freshbulk_tab_id', 'tab-sa-email');
    window.sessionStorage.setItem('freshbulk_tab_session_id', 'sid-sa-email');
    authService.refresh.mockResolvedValue({
      data: {
        accessToken: 'jwt-sa',
        sessionId: 'sid-sa-email',
        user: {
          id: 1,
          fullName: 'Super Admin',
          email: 'sa@freshbulk.com',
          roles: ['SUPER_ADMIN'],
          permissions: ['VIEW_PLATFORM_REPORTS', 'MANAGE_PLATFORM_SETTINGS', 'MANAGE_ADMINS'],
          accountStatus: 'ACTIVE',
          passwordChangeRequired: false,
        },
      },
    });
    emailService.getEmailStatus.mockResolvedValue({
      data: {
        mailEnabled: false,
        smtpHost: 'smtp.gmail.com',
        smtpPort: 587,
        startTlsRequired: true,
        senderName: 'Arun Wholesale Mandi',
        senderAddressMasked: 'no***@freshbulk.com',
        statusMessage: 'Development safe mode (MAIL_ENABLED=false)',
      },
    });
    emailService.getEmailStatistics.mockResolvedValue({
      data: {
        totalEmails: 5,
        sentCount: 3,
        pendingCount: 1,
        failedCount: 1,
        expiredCount: 0,
        smtpAcceptanceRatePercent: 75,
        byType: { WELCOME: 3, LOGIN_ALERT: 2 },
        note: 'Metrics reflect SMTP acceptance.',
      },
    });
    emailService.getEmailLogs.mockResolvedValue({
      data: {
        content: [
          {
            id: 42,
            recipientReference: 'cu***@hotel.com',
            emailType: 'WELCOME',
            subject: 'Welcome to Arun Wholesale Mandi',
            status: 'FAILED',
            attemptCount: 1,
            errorCode: 'MAIL_DISABLED',
            errorSummary: 'SMTP disabled',
            createdAt: '2026-12-23T18:00:00Z',
            retryable: true,
          },
        ],
        page: 0,
        totalPages: 1,
      },
    });
    emailService.retryEmailLog.mockResolvedValue({ data: { id: 42, status: 'SENT' } });

    renderApp(['/super-admin/email-service']);
    expect(await screen.findByRole('heading', { name: /Email Service Dashboard/i })).toBeInTheDocument();
    expect(await screen.findByText(/75%/i)).toBeInTheDocument();

    renderApp(['/super-admin/email-logs']);
    expect(await screen.findByText('cu***@hotel.com')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /^Retry$/i }));
    await waitFor(() => {
      expect(emailService.retryEmailLog).toHaveBeenCalledWith(42);
    });
  });

  it('redirects unverified email login directly to /verify-email without showing Pending Verification / Approval', async () => {
    const user = userEvent.setup();
    authService.login.mockRejectedValueOnce({
      status: 403,
      code: 'EMAIL_NOT_VERIFIED',
      message: 'Please verify your email address before signing in.',
      data: { errorCode: 'EMAIL_NOT_VERIFIED' },
    });

    renderApp(['/login']);

    await user.type(await screen.findByLabelText(/Email Address/i), 'unverified@freshbulk.com');
    await user.type(screen.getByLabelText('Password'), 'StrongPass123456!');
    await user.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(await screen.findByRole('heading', { name: /Verify Your Email/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/Registered Email/i)).toHaveValue('unverified@freshbulk.com');
    expect(screen.queryByText(/Account Pending Verification \/ Approval/i)).not.toBeInTheDocument();
  });

  it('shows Account Pending Approval without Verify Email button when email is verified but admin approval is pending', async () => {
    const user = userEvent.setup();
    authService.login.mockRejectedValueOnce({
      status: 403,
      code: 'ACCOUNT_PENDING_APPROVAL',
      message: 'Your delivery partner account is awaiting administrator approval.',
      data: { errorCode: 'ACCOUNT_PENDING_APPROVAL', verificationStatus: 'PENDING' },
    });

    renderApp(['/login']);

    await user.type(await screen.findByLabelText(/Email Address/i), 'partner@freshbulk.com');
    await user.type(screen.getByLabelText('Password'), 'StrongPass123456!');
    await user.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(await screen.findByRole('heading', { name: /^Account Pending Approval$/i })).toBeInTheDocument();
    expect(
      screen.getByText(/Your email address has been successfully verified\. Your account is awaiting administrator approval\./i)
    ).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Verify Email/i })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Back to Login/i })).toBeInTheDocument();
  });

  it('renders already-verified response safely and displays suspended error on login', async () => {
    const user = userEvent.setup();
    emailService.verifyOtp.mockResolvedValueOnce({
      data: {
        accountStatus: 'ACTIVE',
        emailVerified: true,
        alreadyVerified: true,
        requiresAdminApproval: false,
      },
    });

    renderApp(['/verify-email?email=verified@freshbulk.com']);
    await user.click(await screen.findByLabelText(/Digit 1 of 6/i));
    await user.paste('123456');
    await user.click(screen.getByRole('button', { name: /^Verify Email$/i }));

    expect(await screen.findByText(/Email Already Verified/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Continue to Login/i })).toBeInTheDocument();

    authService.login.mockRejectedValueOnce({
      status: 403,
      code: 'ACCOUNT_SUSPENDED',
      message: 'Your account is currently suspended. Please contact support.',
      data: { errorCode: 'ACCOUNT_SUSPENDED' },
    });

    renderApp(['/login']);
    await user.type(await screen.findByLabelText(/Email Address/i), 'suspended@freshbulk.com');
    await user.type(screen.getByLabelText('Password'), 'StrongPass123456!');
    await user.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(
      await screen.findByText(/Your account is currently suspended\. Please contact support\./i)
    ).toBeInTheDocument();
  });
});
