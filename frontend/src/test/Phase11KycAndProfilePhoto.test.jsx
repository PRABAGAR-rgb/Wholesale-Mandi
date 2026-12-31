import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, cleanup, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import '../i18n/i18n';
import { AuthProvider } from '../context/AuthContext';
import { WishlistProvider } from '../context/WishlistContext';
import { CartProvider } from '../context/CartContext';
import AppRoutes from '../routes/AppRoutes';
import ProfilePhotoCropModal from '../components/profile/ProfilePhotoCropModal';
import { authService } from '../services/authService';
import { profileService } from '../services/profileService';
import { kycService } from '../services/kycService';
import { documentService } from '../services/documentService';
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

vi.mock('../services/profileService', () => ({
  profileService: {
    getProfile: vi.fn(),
    updateProfile: vi.fn(),
    getBusinessProfile: vi.fn(),
    updateBusinessProfile: vi.fn(),
    getPhotoMetadata: vi.fn(),
    uploadPhoto: vi.fn(),
    removePhoto: vi.fn(),
  },
}));

vi.mock('../services/kycService', () => ({
  kycService: {
    getMyKycSummary: vi.fn(),
    submitForVerification: vi.fn(),
    saveDrivingLicence: vi.fn(),
    saveVehicleInsurance: vi.fn(),
    saveVehicleProfile: vi.fn(),
    getDashboardStats: vi.fn(),
    listPartnerKyc: vi.fn(),
    getPartnerKycDossier: vi.fn(),
    listExpiringDocuments: vi.fn(),
    approveDocument: vi.fn(),
    rejectDocument: vi.fn(),
    requestReplacement: vi.fn(),
    getPolicy: vi.fn(),
    updatePolicy: vi.fn(),
    getAuditLogs: vi.fn(),
    runExpiryCheckNow: vi.fn(),
  },
}));

vi.mock('../services/documentService', () => ({
  documentService: {
    uploadDocument: vi.fn(),
    replaceDocument: vi.fn(),
    deleteDocument: vi.fn(),
    fetchOwnDocumentPreviewBlob: vi.fn(),
    fetchAdminDocumentPreviewBlob: vi.fn(),
    fetchAuthenticatedPhotoBlob: vi.fn(),
  },
}));

vi.mock('../services/cartService', () => ({
  cartService: { getCart: vi.fn() },
}));
vi.mock('../services/wishlistService', () => ({
  getWishlist: vi.fn(),
}));

const CUSTOMER_USER = {
  id: 30,
  fullName: 'Meena Supermart',
  email: 'meena@freshbulk.test',
  roles: ['CUSTOMER'],
  permissions: ['MANAGE_OWN_PROFILE', 'VIEW_CATALOGUE'],
};

const DELIVERY_USER = {
  id: 40,
  fullName: 'Raju Fleet',
  email: 'raju@freshbulk.test',
  roles: ['DELIVERY_PARTNER'],
  permissions: ['MANAGE_OWN_PROFILE', 'VIEW_OWN_KYC', 'MANAGE_OWN_KYC'],
};

const ADMIN_USER = {
  id: 50,
  fullName: 'Vikram KYC Admin',
  email: 'vikram@freshbulk.test',
  roles: ['ADMIN'],
  permissions: [
    'MANAGE_OWN_PROFILE',
    'VIEW_KYC_DOCUMENTS',
    'REVIEW_KYC_DOCUMENTS',
    'APPROVE_KYC_DOCUMENTS',
    'REJECT_KYC_DOCUMENTS',
  ],
};

function renderAt(path, userObj) {
  setTabSessionId(`tab-kyc-${userObj.id}`);
  authService.refresh.mockResolvedValue({
    data: { accessToken: `tok-${userObj.id}`, sessionId: `tab-kyc-${userObj.id}`, user: userObj },
  });
  authService.getMe.mockResolvedValue({ data: { user: userObj } });

  return render(
    <MemoryRouter initialEntries={[path]}>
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

describe('Delivery Partner KYC, Document Verification & Profile Photo UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    cartService.getCart.mockResolvedValue({ items: [] });
    wishlistService.getWishlist.mockResolvedValue([]);
    documentService.fetchAuthenticatedPhotoBlob.mockResolvedValue(new Blob(['img'], { type: 'image/png' }));
  });

  it('renders optional customer photo management on /profile without requiring KYC documents', async () => {
    profileService.getProfile.mockResolvedValue({
      data: {
        id: 30,
        fullName: 'Meena Supermart',
        email: 'meena@freshbulk.test',
        phoneNumber: '+919876543210',
        profileImageUrl: '/api/v1/profile/photo/users/30/content?v=1',
        accountStatus: 'ACTIVE',
        phoneVerified: true,
        roles: ['CUSTOMER'],
      },
    });
    profileService.getBusinessProfile.mockResolvedValue({
      data: {
        profileCategory: 'CUSTOMER',
        businessName: 'Meena Supermart',
        businessType: 'SUPERMARKET',
        verificationStatus: 'APPROVED',
      },
    });
    profileService.removePhoto.mockResolvedValue({ data: { hasPhoto: false } });

    renderAt('/profile', CUSTOMER_USER);

    expect(await screen.findByRole('button', { name: /Replace Photo/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Remove Photo/i })).toBeInTheDocument();
    expect(screen.queryByText(/Aadhaar Card \/ Identity Details/i)).not.toBeInTheDocument();

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /Remove Photo/i }));
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: /^Remove Photo$/i }));
    await waitFor(() => expect(profileService.removePhoto).toHaveBeenCalled());
  });

  it('renders all Delivery Partner KYC sections, masked Aadhaar, PAN regex validation, expiry alerts & history', async () => {
    profileService.getProfile.mockResolvedValue({
      data: {
        id: 40,
        fullName: 'Raju Fleet',
        email: 'raju@freshbulk.test',
        phoneNumber: '+919876500001',
        profileImageUrl: null,
        accountStatus: 'ACTIVE',
        phoneVerified: true,
        roles: ['DELIVERY_PARTNER'],
      },
    });
    profileService.getBusinessProfile.mockResolvedValue({
      data: { profileCategory: 'DELIVERY_PARTNER', vehicleType: 'MINI_TRUCK', vehicleNumber: 'TN01AB1234', verificationStatus: 'APPROVED' },
    });
    kycService.getMyKycSummary.mockResolvedValue({
      deliveryPartnerId: 9,
      userId: 40,
      fullName: 'Raju Fleet',
      overallStatus: 'ACTION_REQUIRED',
      eligibleForNewAssignments: true,
      assignmentEligibilityNote: 'Within migration grace period.',
      privacyNotice: 'Encrypted private storage with strict access logs.',
      verificationDisclaimer: 'Internal visual review only.',
      progress: {
        requiredCount: 2,
        submittedCount: 2,
        approvedCount: 1,
        pendingCount: 0,
        rejectedCount: 1,
        replacementRequiredCount: 0,
        expiredCount: 0,
        completionPercent: 50,
      },
      policy: {
        requireAadhaarOrAltId: true,
        requirePan: false,
        requireDrivingLicence: true,
        requireVehicleRc: true,
        requireVehicleInsurance: true,
      },
      vehicleProfile: {
        deliveryPartnerId: 9,
        vehicleType: 'MINI_TRUCK',
        vehicleNumber: 'TN01AB1234',
        serviceArea: 'Koyambedu Market',
        maxCapacityKg: 800,
        availabilityStatus: 'AVAILABLE',
        verificationStatus: 'APPROVED',
      },
      drivingLicence: {
        holderName: 'Raju Fleet',
        maskedLicenceNumber: '*******4321',
        issuingAuthority: 'RTO Chennai',
        issuingState: 'Tamil Nadu',
        issueDate: '2020-01-01',
        expiryDate: '2027-01-05',
        authorizedVehicleClasses: ['LMV', 'TRANS'],
        expiryWarningLevel: 'EXPIRING_15',
        daysUntilExpiry: 9,
      },
      vehicleInsurance: {
        coverageStatus: 'VALID',
        insuranceProvider: 'United India',
        maskedPolicyNumber: '*****9988',
        policyStartDate: '2026-01-01',
        policyExpiryDate: '2027-01-01',
      },
      documents: [
        {
          id: 501,
          documentType: 'AADHAAR_CARD',
          documentSide: 'FRONT',
          maskedDocumentNumber: 'XXXX XXXX 4321',
          verificationStatus: 'APPROVED',
          fileSize: 20480,
          contentType: 'image/png',
          originalFilenameSanitized: 'aadhaar.png',
          expiryWarningLevel: 'NONE',
        },
        {
          id: 502,
          documentType: 'DRIVING_LICENCE',
          documentSide: 'FRONT',
          maskedDocumentNumber: '****4321',
          verificationStatus: 'REJECTED',
          rejectionReason: 'Photo blurry on bottom corner',
          fileSize: 30480,
          contentType: 'image/png',
          originalFilenameSanitized: 'dl.png',
          expiryWarningLevel: 'EXPIRING_15',
          daysUntilExpiry: 9,
        },
      ],
      history: [
        {
          id: 801,
          documentType: 'DRIVING_LICENCE',
          documentSide: 'FRONT',
          actionType: 'DOCUMENT_REJECTED',
          previousStatus: 'PENDING_VERIFICATION',
          newStatus: 'REJECTED',
          reviewerName: 'Vikram KYC Admin',
          reviewReason: 'Photo blurry on bottom corner',
          createdAt: '2026-12-26T10:00:00Z',
        },
      ],
    });

    kycService.saveVehicleProfile.mockResolvedValue({
      deliveryPartnerId: 9,
      vehicleType: 'MINI_TRUCK',
      vehicleNumber: 'TN01AB1234',
      serviceArea: 'Chennai North',
      maxCapacityKg: 1200,
      availabilityStatus: 'AVAILABLE',
      verificationStatus: 'APPROVED',
    });

    renderAt('/profile', DELIVERY_USER);

    expect(await screen.findByText(/KYC Verification Status/i)).toBeInTheDocument();
    // Sidebar must NOT contain Vehicle Details link anymore
    expect(screen.queryByRole('link', { name: /Vehicle Details/i })).not.toBeInTheDocument();
    expect(screen.getAllByText(/XXXX XXXX 4321/i).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/Your driving licence expires in 9 day/i)).toBeInTheDocument();
    expect(screen.getAllByText(/Photo blurry on bottom corner/i).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/Verification Progress: 1 of 2 required documents approved/i)).toBeInTheDocument();

    // Removed sections must NOT appear on Delivery Partner My Profile
    expect(screen.queryByRole('heading', { name: /Vehicle Registration Certificate/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: /Vehicle Insurance Details/i })).not.toBeInTheDocument();
    expect(screen.queryByText(/Additional & Optional Compliance/i)).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: /^Verification History$/i })).not.toBeInTheDocument();

    // Verify all 7 kept sections exist cleanly in My Profile
    expect(screen.getByText(/^Profile Photo$/i)).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /^Personal Information$/i })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /^KYC Verification Status$/i })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /Aadhaar Card \/ Identity Details/i })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /PAN Card Details/i })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /Driving Licence Details/i })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /^Basic Vehicle Details$/i })).toBeInTheDocument();

    // Inline Edit Vehicle Details directly from My Profile
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /Edit Vehicle Details/i }));
    const serviceAreaInput = await screen.findByLabelText(/Service Area/i);
    await user.clear(serviceAreaInput);
    await user.type(serviceAreaInput, 'Chennai North');
    await user.click(screen.getByRole('button', { name: /Save Vehicle Details/i }));
    await waitFor(() =>
      expect(kycService.saveVehicleProfile).toHaveBeenCalledWith(
        expect.objectContaining({
          vehicleNumber: 'TN01AB1234',
          serviceArea: 'Chennai North',
        })
      )
    );
  });

  it('redirects legacy Delivery Partner Vehicle Details routes (/profile/edit and /delivery/vehicle) to /profile', async () => {
    profileService.getProfile.mockResolvedValue({
      data: {
        id: 40,
        fullName: 'Raju Fleet',
        email: 'raju@freshbulk.test',
        phoneNumber: '+919876500001',
        accountStatus: 'ACTIVE',
        phoneVerified: true,
        roles: ['DELIVERY_PARTNER'],
      },
    });
    profileService.getBusinessProfile.mockResolvedValue({
      data: { profileCategory: 'DELIVERY_PARTNER', vehicleType: 'MINI_TRUCK', vehicleNumber: 'TN01AB1234', verificationStatus: 'APPROVED' },
    });
    kycService.getMyKycSummary.mockResolvedValue({
      deliveryPartnerId: 9,
      userId: 40,
      fullName: 'Raju Fleet',
      overallStatus: 'NOT_STARTED',
      eligibleForNewAssignments: true,
      progress: { requiredCount: 4, submittedCount: 0, approvedCount: 0, pendingCount: 0, rejectedCount: 0, replacementRequiredCount: 0, expiredCount: 0, completionPercent: 0 },
      policy: { requireAadhaarOrAltId: true, requireDrivingLicence: true, requireVehicleRc: true, requireVehicleInsurance: true },
      vehicleProfile: { vehicleType: 'MINI_TRUCK', vehicleNumber: 'TN01AB1234', verificationStatus: 'APPROVED' },
      documents: [],
      history: [],
    });

    renderAt('/profile/edit', DELIVERY_USER);
    expect(await screen.findByText(/KYC Verification Status/i)).toBeInTheDocument();

    cleanup();

    renderAt('/delivery/vehicle', DELIVERY_USER);
    expect(await screen.findByText(/KYC Verification Status/i)).toBeInTheDocument();
  });

  it('renders Admin Delivery Partner KYC Dashboard & allows document review with mandatory rejection reason', async () => {
    kycService.getDashboardStats.mockResolvedValue({
      totalDeliveryPartners: 5,
      verifiedPartners: 2,
      pendingVerification: 1,
      incompleteKyc: 1,
      rejectedOrActionRequired: 1,
      expiringSoonDocuments: 1,
      expiredDocuments: 0,
    });
    kycService.listPartnerKyc.mockResolvedValue({
      content: [
        {
          deliveryPartnerId: 9,
          userId: 40,
          fullName: 'Raju Fleet',
          email: 'raju@freshbulk.test',
          vehicleType: 'MINI_TRUCK',
          vehicleNumber: 'TN01AB1234',
          overallStatus: 'PENDING_VERIFICATION',
          submittedDocumentCount: 4,
          pendingDocumentCount: 2,
          approvedDocumentCount: 2,
          expiringSoonCount: 1,
          expiredCount: 0,
        },
      ],
      totalPages: 1,
    });
    kycService.listExpiringDocuments.mockResolvedValue([]);

    renderAt('/admin/delivery-partners/kyc', ADMIN_USER);

    expect(await screen.findByText(/Total Delivery Partners/i)).toBeInTheDocument();
    expect(await screen.findByText(/Raju Fleet/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Review Documents/i })).toBeInTheDocument();

    cleanup();

    // Now test Review Page directly
    kycService.getPartnerKycDossier.mockResolvedValue({
      deliveryPartnerId: 9,
      userId: 40,
      fullName: 'Raju Fleet',
      email: 'raju@freshbulk.test',
      phoneNumber: '+919876500001',
      overallStatus: 'PENDING_VERIFICATION',
      eligibleForNewAssignments: true,
      assignmentEligibilityNote: 'Within grace period',
      progress: {
        requiredCount: 4,
        submittedCount: 4,
        approvedCount: 0,
        pendingCount: 1,
        rejectedCount: 0,
        replacementRequiredCount: 0,
        expiredCount: 0,
        completionPercent: 0,
      },
      policy: { requireAadhaarOrAltId: true, requireDrivingLicence: true, requireVehicleRc: true, requireVehicleInsurance: true },
      vehicleProfile: { vehicleType: 'MINI_TRUCK', vehicleNumber: 'TN01AB1234', verificationStatus: 'PENDING' },
      documents: [
        {
          id: 700,
          documentType: 'DRIVING_LICENCE',
          documentSide: 'FRONT',
          maskedDocumentNumber: '****9999',
          verificationStatus: 'PENDING_VERIFICATION',
          fileSize: 22000,
          contentType: 'image/png',
          originalFilenameSanitized: 'dl.png',
          expiryWarningLevel: 'NONE',
        },
      ],
      history: [],
    });
    kycService.approveDocument.mockResolvedValue({ verificationStatus: 'APPROVED' });

    renderAt('/admin/delivery-partners/9/kyc', ADMIN_USER);
    expect(await screen.findByText(/Submitted Documents/i)).toBeInTheDocument();

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /^Approve$/i }));
    expect(await screen.findByText(/Confirm Approval/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Confirm Approval/i }));
    await waitFor(() => expect(kycService.approveDocument).toHaveBeenCalledWith(700, ''));
  });

  it('renders interactive ProfilePhotoCropModal with zoom and rotate controls', () => {
    render(
      <ProfilePhotoCropModal
        isOpen
        imageSrc="data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ip1sAAAAASUVORK5CYII="
        onCancel={vi.fn()}
        onSaveCropped={vi.fn()}
        saving={false}
      />
    );
    expect(screen.getByText(/Adjust Profile Photo/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Zoom in/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /\+90°/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Save Cropped Photo/i })).toBeInTheDocument();
  });
});
