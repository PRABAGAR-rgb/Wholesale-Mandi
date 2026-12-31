import { useCallback, useEffect, useState } from 'react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import ProfilePhotoUpload from '../../components/profile/ProfilePhotoUpload';
import PersonalInformationCard from '../../components/profile/PersonalInformationCard';
import KycOverviewCard from '../../components/profile/KycOverviewCard';
import AadhaarCardSection from '../../components/profile/AadhaarCardSection';
import PanCardSection from '../../components/profile/PanCardSection';
import DrivingLicenceSection from '../../components/profile/DrivingLicenceSection';
import BasicVehicleDetailsSection from '../../components/profile/BasicVehicleDetailsSection';
import DocumentPreviewModal from '../../components/profile/DocumentPreviewModal';
import { profileService } from '../../services/profileService';
import { kycService } from '../../services/kycService';
import { useAuth } from '../../hooks/useAuth';
import { ROLES } from '../../constants/roles';

export default function Profile() {
  const { roles } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles);
  const isDeliveryPartner = roles.includes(ROLES.DELIVERY_PARTNER);

  const [personal, setPersonal] = useState(null);
  const [business, setBusiness] = useState(null);
  const [kycSummary, setKycSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [submittingKyc, setSubmittingKyc] = useState(false);
  const [submitMessage, setSubmitMessage] = useState('');
  const [submitError, setSubmitError] = useState('');
  const [previewDoc, setPreviewDoc] = useState(null);

  const loadProfiles = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const pRes = await profileService.getProfile();
      setPersonal(pRes.data);

      const businessPromise = profileService.getBusinessProfile().catch(() => null);
      const kycPromise = isDeliveryPartner ? kycService.getMyKycSummary().catch(() => null) : Promise.resolve(null);

      const [bRes, kycRes] = await Promise.all([businessPromise, kycPromise]);
      setBusiness(bRes?.data || null);
      setKycSummary(kycRes || null);
    } catch (err) {
      setError(err?.message || 'Unable to load profile.');
    } finally {
      setLoading(false);
    }
  }, [isDeliveryPartner]);

  useEffect(() => {
    loadProfiles();
  }, [loadProfiles]);

  const handlePhotoUpdated = (nextPhotoUrl) => {
    setPersonal((prev) => (prev ? { ...prev, profileImageUrl: nextPhotoUrl } : prev));
  };

  const handleSubmitKyc = async () => {
    setSubmittingKyc(true);
    setSubmitMessage('');
    setSubmitError('');
    try {
      const updated = await kycService.submitForVerification();
      setKycSummary(updated);
      setSubmitMessage('Your KYC documents have been submitted for review.');
    } catch (err) {
      setSubmitError(err?.message || 'Unable to submit KYC documents for review.');
    } finally {
      setSubmittingKyc(false);
    }
  };

  return (
    <DashboardLayout
      title="My Profile"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Account' }, { label: 'My Profile' }]}
      navItems={navItems}
    >
      {loading ? (
        <LoadingSpinner label="Loading profile..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadProfiles} />
      ) : (
        <div className="space-y-5">
          {/* 1. Profile Photo */}
          <ProfilePhotoUpload
            fullName={personal?.fullName || ''}
            photoUrl={personal?.profileImageUrl || null}
            accountStatus={personal?.accountStatus}
            roles={personal?.roles || []}
            onPhotoUpdated={handlePhotoUpdated}
          />

          {/* 2. Personal Information */}
          <PersonalInformationCard
            personal={personal}
            inlineEditable={isDeliveryPartner}
            onPersonalUpdated={(updatedPersonal) =>
              setPersonal((prev) => (prev ? { ...prev, ...updatedPersonal } : updatedPersonal))
            }
          />

          {/* Existing Business Profile preserved for Customers & Suppliers */}
          {business && business.profileCategory !== 'DELIVERY_PARTNER' && (
            <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
              <h2 className="font-display text-lg font-bold text-dark">
                {business.profileCategory === 'CUSTOMER'
                  ? 'Wholesale Buyer Business Profile'
                  : 'Supplier Business Profile'}
              </h2>
              <dl className="mt-4 grid grid-cols-1 gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
                {business.businessName && (
                  <div>
                    <dt className="text-xs text-muted">Business Name</dt>
                    <dd className="mt-1 font-semibold text-dark">{business.businessName}</dd>
                  </div>
                )}
                {business.businessType && (
                  <div>
                    <dt className="text-xs text-muted">Business Type</dt>
                    <dd className="mt-1 font-semibold text-dark">{business.businessType}</dd>
                  </div>
                )}
                {business.supplierName && (
                  <div>
                    <dt className="text-xs text-muted">Supplier Name</dt>
                    <dd className="mt-1 font-semibold text-dark">{business.supplierName}</dd>
                  </div>
                )}
                <div>
                  <dt className="text-xs text-muted">Verification Status</dt>
                  <dd className="mt-1 font-semibold text-primary">
                    {business.verificationStatus}
                  </dd>
                </div>
                {business.rejectionReason && (
                  <div className="sm:col-span-2">
                    <dt className="text-xs text-muted">Reviewer Notes</dt>
                    <dd className="mt-1 text-danger">{business.rejectionReason}</dd>
                  </div>
                )}
              </dl>
            </div>
          )}

          {/* Delivery Partner Sections (Strictly 3..7 on My Profile) */}
          {isDeliveryPartner && kycSummary && (
            <>
              {/* 3. KYC Verification Status */}
              <KycOverviewCard
                kycSummary={kycSummary}
                submitting={submittingKyc}
                onSubmitForReview={handleSubmitKyc}
                submitMessage={submitMessage}
                submitError={submitError}
              />

              {/* 4. Aadhaar Card Details */}
              <AadhaarCardSection
                documents={kycSummary.documents || []}
                required={Boolean(kycSummary.policy?.requireAadhaarOrAltId)}
                onRefresh={loadProfiles}
                onPreview={setPreviewDoc}
              />

              {/* 5. PAN Card Details */}
              <PanCardSection
                documents={kycSummary.documents || []}
                required={Boolean(kycSummary.policy?.requirePan)}
                onRefresh={loadProfiles}
                onPreview={setPreviewDoc}
              />

              {/* 6. Driving Licence Details */}
              <DrivingLicenceSection
                drivingLicence={kycSummary.drivingLicence}
                documents={kycSummary.documents || []}
                required={Boolean(kycSummary.policy?.requireDrivingLicence)}
                onRefresh={loadProfiles}
                onPreview={setPreviewDoc}
              />

              {/* 7. Basic Vehicle Details */}
              <BasicVehicleDetailsSection
                vehicleProfile={kycSummary.vehicleProfile}
                onRefresh={loadProfiles}
              />
            </>
          )}
        </div>
      )}

      <DocumentPreviewModal
        isOpen={Boolean(previewDoc)}
        documentItem={previewDoc}
        onClose={() => setPreviewDoc(null)}
      />
    </DashboardLayout>
  );
}
