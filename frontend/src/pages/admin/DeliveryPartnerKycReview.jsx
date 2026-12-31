import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AlertTriangle, Check, Eye, RefreshCw, ShieldAlert, X } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import ConfirmDialog from '../../components/common/ConfirmDialog';
import ProfileAvatar from '../../components/profile/ProfileAvatar';
import DocumentStatusBadge from '../../components/profile/DocumentStatusBadge';
import KycProgressIndicator from '../../components/profile/KycProgressIndicator';
import DocumentPreviewModal from '../../components/profile/DocumentPreviewModal';
import VerificationHistory from '../../components/profile/VerificationHistory';
import { kycService } from '../../services/kycService';
import { useAuth } from '../../hooks/useAuth';
import { PERMISSIONS } from '../../constants/permissions';
import { ROUTES } from '../../constants/routes';

export default function DeliveryPartnerKycReview() {
  const { id } = useParams();
  const { user, roles, permissions, hasPermission } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [dossier, setDossier] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [previewDoc, setPreviewDoc] = useState(null);

  // Confirm Dialog State: { mode: 'APPROVE' | 'REJECT' | 'REPLACE', doc }
  const [decisionState, setDecisionState] = useState(null);
  const [reason, setReason] = useState('');
  const [reviewerNotes, setReviewerNotes] = useState('');
  const [submittingDecision, setSubmittingDecision] = useState(false);

  const canApprove = hasPermission(PERMISSIONS.APPROVE_KYC_DOCUMENTS);
  const canReject = hasPermission(PERMISSIONS.REJECT_KYC_DOCUMENTS);

  const loadDossier = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await kycService.getPartnerKycDossier(id);
      setDossier(data);
    } catch (err) {
      setError(err?.message || 'Unable to load partner KYC dossier.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadDossier();
  }, [loadDossier]);

  const isSelfAccount = Boolean(user?.id && dossier?.userId && user.id === dossier.userId);

  const executeDecision = async () => {
    if (!decisionState?.doc) return;
    const { mode, doc } = decisionState;
    if ((mode === 'REJECT' || mode === 'REPLACE') && !reason.trim()) {
      return;
    }

    setSubmittingDecision(true);
    setError('');
    setFeedback('');
    try {
      if (mode === 'APPROVE') {
        await kycService.approveDocument(doc.id, reviewerNotes.trim());
        setFeedback(`Approved ${doc.documentType.replaceAll('_', ' ')} (${doc.documentSide}).`);
      } else if (mode === 'REJECT') {
        await kycService.rejectDocument(doc.id, reason.trim(), reviewerNotes.trim());
        setFeedback(`Rejected ${doc.documentType.replaceAll('_', ' ')} (${doc.documentSide}).`);
      } else {
        await kycService.requestReplacement(doc.id, reason.trim(), reviewerNotes.trim());
        setFeedback(`Requested replacement for ${doc.documentType.replaceAll('_', ' ')} (${doc.documentSide}).`);
      }
      setDecisionState(null);
      setReason('');
      setReviewerNotes('');
      await loadDossier();
    } catch (err) {
      setError(err?.message || 'Failed to record KYC review decision.');
      setDecisionState(null);
    } finally {
      setSubmittingDecision(false);
    }
  };

  return (
    <DashboardLayout
      title={dossier ? `KYC Review: ${dossier.fullName}` : 'KYC Document Review'}
      roleLabel={roleLabel}
      breadcrumbs={[
        { label: 'Admin', to: ROUTES.ADMIN_DASHBOARD },
        { label: 'Delivery Partner KYC', to: ROUTES.ADMIN_DELIVERY_KYC },
        { label: `Partner #${id}` },
      ]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <Link to={ROUTES.ADMIN_DELIVERY_KYC} className="text-xs font-semibold text-primary hover:underline">
            &larr; Back to Delivery Partner KYC Queue
          </Link>
        </div>

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-xs font-semibold text-primary">
            {feedback}
          </div>
        )}
        {error && <ErrorMessage message={error} onRetry={loadDossier} />}

        {loading ? (
          <LoadingSpinner label="Loading confidential KYC dossier..." />
        ) : dossier ? (
          <>
            {isSelfAccount && (
              <div className="flex items-center gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-semibold text-danger">
                <ShieldAlert className="h-4 w-4 shrink-0" />
                <span>Self-approval prevention active: you cannot approve or reject your own KYC submissions.</span>
              </div>
            )}

            {/* Partner Header & Masked Summary */}
            <div className="rounded-2xl border border-emerald-100 bg-white p-6 shadow-sm space-y-5">
              <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex items-center gap-4">
                  <ProfileAvatar src={dossier.profileImageUrl} fullName={dossier.fullName} size="lg" />
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="font-display text-xl font-bold text-dark">{dossier.fullName}</h2>
                      <DocumentStatusBadge status={dossier.overallStatus} />
                    </div>
                    <p className="mt-0.5 text-xs text-muted">
                      Partner #{dossier.deliveryPartnerId} · {dossier.email} · {dossier.phoneNumber}
                    </p>
                    <p className="mt-1 text-xs text-dark">
                      Vehicle: <strong>{dossier.vehicleProfile?.vehicleType}</strong> ({dossier.vehicleProfile?.vehicleNumber}) · Partner Approval:{' '}
                      <strong>{dossier.vehicleProfile?.verificationStatus}</strong>
                    </p>
                  </div>
                </div>
                <div className="rounded-xl bg-surface px-4 py-2.5 text-xs">
                  <p className="text-muted">Assignment Eligibility</p>
                  <p className={`font-bold ${dossier.eligibleForNewAssignments ? 'text-primary' : 'text-danger'}`}>
                    {dossier.eligibleForNewAssignments ? 'ELIGIBLE' : 'ACTION REQUIRED'}
                  </p>
                  <p className="text-[11px] text-muted">{dossier.assignmentEligibilityNote}</p>
                </div>
              </div>

              <KycProgressIndicator
                progress={dossier.progress}
                policy={dossier.policy}
                documents={dossier.documents}
              />

              {/* Masked DL & Insurance Metadata */}
              <div className="grid grid-cols-1 gap-4 md:grid-cols-2 text-xs">
                <div className="rounded-xl border border-gray-200 bg-surface/60 p-4">
                  <p className="font-bold text-dark">Driving Licence Metadata (Masked)</p>
                  {dossier.drivingLicence ? (
                    <dl className="mt-2 space-y-1">
                      <div><dt className="inline text-muted">Holder: </dt><dd className="inline font-semibold">{dossier.drivingLicence.holderName}</dd></div>
                      <div><dt className="inline text-muted">Masked Number: </dt><dd className="inline font-mono font-semibold">{dossier.drivingLicence.maskedLicenceNumber}</dd></div>
                      <div><dt className="inline text-muted">Authority / State: </dt><dd className="inline">{dossier.drivingLicence.issuingAuthority} ({dossier.drivingLicence.issuingState})</dd></div>
                      <div><dt className="inline text-muted">Validity: </dt><dd className="inline">{dossier.drivingLicence.issueDate} to {dossier.drivingLicence.expiryDate}</dd></div>
                      <div><dt className="inline text-muted">Classes: </dt><dd className="inline font-semibold">{dossier.drivingLicence.authorizedVehicleClasses?.join(', ')}</dd></div>
                    </dl>
                  ) : (
                    <p className="mt-2 text-muted">Driving licence metadata not recorded yet.</p>
                  )}
                </div>

                <div className="rounded-xl border border-gray-200 bg-surface/60 p-4">
                  <p className="font-bold text-dark">Vehicle Insurance Metadata (Masked)</p>
                  {dossier.vehicleInsurance && dossier.vehicleInsurance.coverageStatus !== 'NOT_SUBMITTED' ? (
                    <dl className="mt-2 space-y-1">
                      <div><dt className="inline text-muted">Provider: </dt><dd className="inline font-semibold">{dossier.vehicleInsurance.insuranceProvider}</dd></div>
                      <div><dt className="inline text-muted">Masked Policy: </dt><dd className="inline font-mono font-semibold">{dossier.vehicleInsurance.maskedPolicyNumber}</dd></div>
                      <div><dt className="inline text-muted">Validity: </dt><dd className="inline">{dossier.vehicleInsurance.policyStartDate} to {dossier.vehicleInsurance.policyExpiryDate}</dd></div>
                      <div><dt className="inline text-muted">Coverage Status: </dt><dd className="inline"><DocumentStatusBadge status={dossier.vehicleInsurance.coverageStatus} /></dd></div>
                    </dl>
                  ) : (
                    <p className="mt-2 text-muted">Vehicle insurance metadata not recorded yet.</p>
                  )}
                </div>
              </div>
            </div>

            {/* Individual Document Review Cards */}
            <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-display text-lg font-bold text-dark">Submitted Documents</h3>
                <span className="text-xs text-muted">
                  Manual review confirms uploaded image/PDF legibility only (not UIDAI / NSDL / RTO verification).
                </span>
              </div>

              {(!dossier.documents || dossier.documents.length === 0) ? (
                <p className="rounded-xl bg-surface p-4 text-xs text-muted">
                  This delivery partner has not uploaded any documents yet.
                </p>
              ) : (
                <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                  {dossier.documents.map((doc) => (
                    <div key={doc.id} className="rounded-xl border border-gray-200 p-4 space-y-3 text-xs">
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <p className="text-sm font-bold text-dark">
                            {doc.documentType.replaceAll('_', ' ')} ({doc.documentSide})
                          </p>
                          <p className="text-muted">
                            {doc.originalFilenameSanitized} · {Math.max(1, Math.round((doc.fileSize || 0) / 1024))} KB
                          </p>
                        </div>
                        <DocumentStatusBadge status={doc.verificationStatus} />
                      </div>

                      <div className="space-y-1 rounded-lg bg-surface p-2.5">
                        {doc.maskedDocumentNumber && (
                          <p><strong>Masked Number:</strong> <span className="font-mono">{doc.maskedDocumentNumber}</span></p>
                        )}
                        {doc.documentHolderName && (
                          <p><strong>Holder / Provider:</strong> {doc.documentHolderName}</p>
                        )}
                        {doc.expiryDate && (
                          <p>
                            <strong>Expiry Date:</strong> {doc.expiryDate}{' '}
                            {doc.expiryWarningLevel !== 'NONE' && (
                              <span className="ml-1 inline-flex items-center gap-1 font-semibold text-amber-800">
                                <AlertTriangle className="h-3.5 w-3.5" />
                                {doc.expiryWarningLevel === 'EXPIRED' ? 'Expired' : `${doc.daysUntilExpiry}d remaining`}
                              </span>
                            )}
                          </p>
                        )}
                        {doc.rejectionReason && (
                          <p className="text-danger"><strong>Previous Feedback:</strong> {doc.rejectionReason}</p>
                        )}
                      </div>

                      <div className="flex flex-wrap gap-2 pt-1">
                        <button
                          type="button"
                          onClick={() => setPreviewDoc(doc)}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-200 bg-mint-bg px-3 py-1.5 font-semibold text-primary hover:bg-emerald-100 cursor-pointer"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          Preview Document
                        </button>

                        {canApprove && (
                          <button
                            type="button"
                            disabled={isSelfAccount}
                            onClick={() => {
                              setReason('');
                              setReviewerNotes('');
                              setDecisionState({ mode: 'APPROVE', doc });
                            }}
                            className="inline-flex items-center gap-1.5 rounded-lg bg-primary px-3 py-1.5 font-semibold text-white hover:bg-primary-dark disabled:opacity-40 cursor-pointer"
                          >
                            <Check className="h-3.5 w-3.5" />
                            Approve
                          </button>
                        )}

                        {canReject && (
                          <>
                            <button
                              type="button"
                              disabled={isSelfAccount}
                              onClick={() => {
                                setReason('');
                                setReviewerNotes('');
                                setDecisionState({ mode: 'REJECT', doc });
                              }}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-red-50 px-3 py-1.5 font-semibold text-danger hover:bg-red-100 disabled:opacity-40 cursor-pointer"
                            >
                              <X className="h-3.5 w-3.5" />
                              Reject
                            </button>
                            <button
                              type="button"
                              disabled={isSelfAccount}
                              onClick={() => {
                                setReason('');
                                setReviewerNotes('');
                                setDecisionState({ mode: 'REPLACE', doc });
                              }}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-amber-200 bg-amber-50 px-3 py-1.5 font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-40 cursor-pointer"
                            >
                              <RefreshCw className="h-3.5 w-3.5" />
                              Request Replacement
                            </button>
                          </>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <VerificationHistory history={dossier.history || []} />
          </>
        ) : null}
      </div>

      <DocumentPreviewModal
        isOpen={Boolean(previewDoc)}
        documentItem={previewDoc}
        adminMode
        onClose={() => setPreviewDoc(null)}
      />

      <ConfirmDialog
        open={Boolean(decisionState)}
        title={
          decisionState?.mode === 'APPROVE'
            ? `Approve ${decisionState?.doc?.documentType?.replaceAll('_', ' ')}?`
            : decisionState?.mode === 'REPLACE'
            ? `Request Replacement for ${decisionState?.doc?.documentType?.replaceAll('_', ' ')}?`
            : `Reject ${decisionState?.doc?.documentType?.replaceAll('_', ' ')}?`
        }
        message="Confirm this verification action. Your reviewer identity, timestamp, and reason/notes are permanently logged in Verification History."
        confirmLabel={
          decisionState?.mode === 'APPROVE'
            ? 'Confirm Approval'
            : decisionState?.mode === 'REPLACE'
            ? 'Request Replacement'
            : 'Confirm Rejection'
        }
        variant={decisionState?.mode === 'APPROVE' ? 'primary' : 'danger'}
        confirmDisabled={
          (decisionState?.mode === 'REJECT' || decisionState?.mode === 'REPLACE') && !reason.trim()
        }
        loading={submittingDecision}
        onCancel={() => setDecisionState(null)}
        onConfirm={executeDecision}
      >
        <div className="space-y-3">
          {(decisionState?.mode === 'REJECT' || decisionState?.mode === 'REPLACE') && (
            <div>
              <label htmlFor="kyc-decision-reason" className="block text-xs font-semibold text-dark">
                Reason Required (visible to delivery partner) *
              </label>
              <textarea
                id="kyc-decision-reason"
                rows={2}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Explain clearly what is blurred, mismatched, expired, or missing..."
                className="mt-1 w-full rounded-xl border border-gray-200 p-2.5 text-xs focus:border-primary focus:outline-none"
              />
            </div>
          )}
          <div>
            <label htmlFor="kyc-reviewer-notes" className="block text-xs font-semibold text-dark">
              Verification Notes (Optional)
            </label>
            <input
              id="kyc-reviewer-notes"
              type="text"
              value={reviewerNotes}
              onChange={(e) => setReviewerNotes(e.target.value)}
              placeholder="Internal verification remarks..."
              className="mt-1 w-full rounded-xl border border-gray-200 px-3 py-2 text-xs focus:border-primary focus:outline-none"
            />
          </div>
        </div>
      </ConfirmDialog>
    </DashboardLayout>
  );
}
