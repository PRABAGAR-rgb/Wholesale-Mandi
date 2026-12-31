import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Banknote,
  CheckCircle2,
  KeyRound,
  Loader2,
  Navigation,
  XCircle,
} from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { DELIVERY_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { formatCurrency } from '../../utils/currencyFormatter';

const NEXT_STATUS_STEPS = [
  { status: 'ACCEPTED', label: 'Accept Assignment' },
  { status: 'PICKED_UP', label: 'Mark Picked Up' },
  { status: 'IN_TRANSIT', label: 'Mark In Transit' },
  { status: 'OUT_FOR_DELIVERY', label: 'Out For Delivery (Issues Customer OTP)' },
  { status: 'ARRIVED', label: 'Arrived at Buyer Location' },
];

export default function DeliveryDetails() {
  const { id } = useParams();
  const [delivery, setDelivery] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [busy, setBusy] = useState(false);

  const [otpInput, setOtpInput] = useState('');
  const [recipientName, setRecipientName] = useState('');
  const [ackNote, setAckNote] = useState('');

  const [codMethod, setCodMethod] = useState('CASH');
  const [codRemarks, setCodRemarks] = useState('');
  const [failCategory, setFailCategory] = useState('CUSTOMER_UNAVAILABLE');
  const [failRemarks, setFailRemarks] = useState('');

  const loadDelivery = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await deliveryOpsService.getMyDeliveryDetails(id);
      setDelivery(data);
    } catch (err) {
      setError(err?.message || 'Unable to load delivery assignment details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadDelivery();
  }, [loadDelivery]);

  const handleStatusChange = async (targetStatus) => {
    setBusy(true);
    setError('');
    setFeedback('');
    try {
      const updated = await deliveryOpsService.updateDeliveryStatus(id, {
        targetStatus,
        remarks: `Partner updated status to ${targetStatus}`,
      });
      setDelivery(updated);
      setFeedback(
        targetStatus === 'OUT_FOR_DELIVERY'
          ? 'Marked OUT FOR DELIVERY. A 6-digit Delivery Confirmation OTP has been sent directly to the customer.'
          : `Status updated to ${targetStatus.replace(/_/g, ' ')}.`
      );
    } catch (err) {
      setError(err?.message || 'Unable to update delivery status.');
    } finally {
      setBusy(false);
    }
  };

  const handleShareLocation = () => {
    if (!navigator.geolocation) {
      setError('Browser Geolocation API is not supported on this device.');
      return;
    }
    setBusy(true);
    setError('');
    setFeedback('');
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        try {
          await deliveryOpsService.submitPartnerLocation(id, {
            latitude: Number(pos.coords.latitude.toFixed(6)),
            longitude: Number(pos.coords.longitude.toFixed(6)),
            accuracyMeters: Number((pos.coords.accuracy || 0).toFixed(2)),
          });
          setFeedback('Live GPS coordinates shared safely with customer tracking.');
          loadDelivery();
        } catch (err) {
          setError(err?.message || 'Failed to upload GPS coordinates.');
        } finally {
          setBusy(false);
        }
      },
      (geoErr) => {
        setBusy(false);
        setError(geoErr?.message || 'Location permission declined by browser.');
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  };

  const handleRecordCod = async (e) => {
    e.preventDefault();
    if (!delivery) return;
    setBusy(true);
    setError('');
    setFeedback('');
    try {
      await deliveryOpsService.recordCodCollection(id, {
        collectedAmount: Number(delivery.codExpectedAmount),
        collectionMethod: codMethod,
        remarks: codRemarks.trim() || null,
      });
      setFeedback('COD payment recorded successfully.');
      loadDelivery();
    } catch (err) {
      setError(err?.message || 'Unable to record COD payment.');
    } finally {
      setBusy(false);
    }
  };

  const handleVerifyOtp = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setFeedback('');
    try {
      const updated = await deliveryOpsService.verifyDeliveryOtp(id, {
        otp: otpInput.trim(),
        recipientName: recipientName.trim() || null,
        acknowledgementNote: ackNote.trim() || null,
      });
      setDelivery(updated);
      setOtpInput('');
      setFeedback('Delivery OTP verified and shipment marked DELIVERED!');
    } catch (err) {
      setError(err?.message || 'Invalid or expired delivery OTP.');
    } finally {
      setBusy(false);
    }
  };

  const handleReportFailure = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const updated = await deliveryOpsService.updateDeliveryStatus(id, {
        targetStatus: 'DELIVERY_FAILED',
        failureCategory: failCategory,
        remarks: failRemarks.trim() || 'Delivery attempt failed.',
      });
      setDelivery(updated);
      setFeedback('Delivery failure reported to dispatch team.');
    } catch (err) {
      setError(err?.message || 'Unable to report failure.');
    } finally {
      setBusy(false);
    }
  };

  const codPending =
    delivery &&
    delivery.paymentMethod === 'CASH_ON_DELIVERY' &&
    delivery.paymentStatus !== 'PAID' &&
    Number(delivery.codCollectedAmount || 0) < Number(delivery.codExpectedAmount || 0);

  return (
    <DashboardLayout
      title={delivery ? `Delivery ${delivery.trackingNumber}` : 'Delivery Console'}
      roleLabel="Delivery Partner"
      breadcrumbs={[{ label: 'Assignments', to: ROUTES.DELIVERY_ASSIGNMENTS }, { label: `#${id}` }]}
      navItems={DELIVERY_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Loading delivery console..." />
      ) : error && !delivery ? (
        <ErrorMessage message={error} onRetry={loadDelivery} />
      ) : delivery ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <Link to={ROUTES.DELIVERY_ASSIGNMENTS} className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
              <ArrowLeft className="h-4 w-4" /> Back to Assignments
            </Link>
            <div className="flex flex-wrap items-center gap-2">
              <OrderStatusBadge status={delivery.deliveryStatus} />
              <OrderStatusBadge status={delivery.paymentStatus} />
            </div>
          </div>

          {error && <div className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-danger">{error}</div>}
          {feedback && <div className="rounded-xl border border-emerald-200 bg-mint-bg p-3 text-sm text-primary">{feedback}</div>}

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <div className="space-y-6 lg:col-span-7">
              {/* Buyer & Shipment Details */}
              <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
                <h2 className="font-display text-lg font-bold text-dark">Order {delivery.orderNumber}</h2>
                <div className="grid grid-cols-1 gap-3 rounded-xl bg-surface p-4 text-xs sm:grid-cols-2">
                  <div>
                    <p className="font-semibold text-muted">Buyer</p>
                    <p className="mt-0.5 font-bold text-dark">{delivery.customerBusinessName || delivery.customerName}</p>
                    <p className="text-muted">Phone: {delivery.customerPhone}</p>
                  </div>
                  <div>
                    <p className="font-semibold text-muted">Load &amp; Slot</p>
                    <p className="mt-0.5 font-bold text-dark">{delivery.totalPackageWeightKg} kg · {delivery.deliveryZoneName || 'Wholesale'}</p>
                    <p className="text-muted">{delivery.deliverySlotLabel || 'Standard Dispatch'}</p>
                  </div>
                </div>
                {delivery.deliveryStatus !== 'DELIVERED' && delivery.deliveryStatus !== 'CANCELLED' && (
                  <div className="space-y-3 pt-2">
                    <p className="text-xs font-semibold uppercase text-muted">Advance Delivery Workflow</p>
                    <div className="flex flex-wrap gap-2">
                      {NEXT_STATUS_STEPS.map((st) => (
                        <button
                          key={st.status}
                          type="button"
                          disabled={busy || delivery.deliveryStatus === st.status}
                          onClick={() => handleStatusChange(st.status)}
                          className="rounded-xl border border-emerald-200 bg-mint-bg px-3.5 py-2 text-xs font-semibold text-primary hover:bg-emerald-100 disabled:opacity-50"
                        >
                          {st.label}
                        </button>
                      ))}
                      <button
                        type="button"
                        disabled={busy}
                        onClick={handleShareLocation}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-dark px-3.5 py-2 text-xs font-semibold text-white hover:bg-gray-800 disabled:opacity-50"
                      >
                        <Navigation className="h-3.5 w-3.5" /> Share Live Location
                      </button>
                    </div>
                  </div>
                )}
              </div>

              {/* COD Collection Form */}
              {codPending && delivery.deliveryStatus !== 'DELIVERED' && (
                <form onSubmit={handleRecordCod} className="rounded-2xl border border-amber-200 bg-amber-50/50 p-6 shadow-xs space-y-4">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <Banknote className="h-5 w-5 text-amber-700" />
                      <h3 className="font-display text-base font-bold text-dark">Record COD Payment Collection</h3>
                    </div>
                    <span className="font-display text-lg font-bold text-amber-900">
                      {formatCurrency(delivery.codExpectedAmount)}
                    </span>
                  </div>
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <select
                      value={codMethod}
                      onChange={(e) => setCodMethod(e.target.value)}
                      className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                    >
                      <option value="CASH">Cash Collected</option>
                      <option value="UPI_AT_DOOR">Partner UPI / QR Collected</option>
                    </select>
                    <input
                      type="text"
                      placeholder="Notes or receipt reference..."
                      value={codRemarks}
                      onChange={(e) => setCodRemarks(e.target.value)}
                      className="rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={busy}
                    className="inline-flex items-center gap-2 rounded-xl bg-amber-600 px-4 py-2 text-xs font-semibold text-white hover:bg-amber-700"
                  >
                    Confirm COD Collected ({formatCurrency(delivery.codExpectedAmount)})
                  </button>
                </form>
              )}

              {/* OTP Handover Form */}
              {delivery.deliveryStatus !== 'DELIVERED' && delivery.deliveryStatus !== 'CANCELLED' && (
                <form onSubmit={handleVerifyOtp} className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-xs space-y-4">
                  <div className="flex items-center gap-2">
                    <KeyRound className="h-5 w-5 text-primary" />
                    <h3 className="font-display text-base font-bold text-dark">Customer OTP Handover &amp; POD</h3>
                  </div>
                  <p className="text-xs text-muted">
                    Ask the customer for the 6-digit Delivery OTP shown on their Track Order page or email. Never guess OTPs.
                  </p>
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                    <input
                      type="text"
                      required
                      maxLength={6}
                      minLength={6}
                      value={otpInput}
                      onChange={(e) => setOtpInput(e.target.value)}
                      placeholder="6-Digit OTP *"
                      className="rounded-xl border border-gray-200 px-3 py-2 font-mono text-sm tracking-widest"
                    />
                    <input
                      type="text"
                      value={recipientName}
                      onChange={(e) => setRecipientName(e.target.value)}
                      placeholder="Receiver Name"
                      className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    />
                    <input
                      type="text"
                      value={ackNote}
                      onChange={(e) => setAckNote(e.target.value)}
                      placeholder="POD Condition Note"
                      className="rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={busy || codPending}
                    className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-50"
                  >
                    {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : <CheckCircle2 className="h-4 w-4" />}
                    {codPending ? 'Record COD Payment First' : 'Verify OTP & Complete Delivery'}
                  </button>
                </form>
              )}
            </div>

            <div className="space-y-6 lg:col-span-5">
              {/* Report Failure */}
              {delivery.deliveryStatus !== 'DELIVERED' && delivery.deliveryStatus !== 'CANCELLED' && (
                <form onSubmit={handleReportFailure} className="rounded-2xl border border-red-200 bg-white p-5 shadow-xs space-y-3">
                  <div className="flex items-center gap-2 text-danger">
                    <XCircle className="h-4 w-4" />
                    <h3 className="font-display text-sm font-bold">Report Delivery Failure</h3>
                  </div>
                  <select
                    value={failCategory}
                    onChange={(e) => setFailCategory(e.target.value)}
                    className="w-full rounded-xl border border-gray-200 px-3 py-2 text-xs"
                  >
                    <option value="CUSTOMER_UNAVAILABLE">Customer Unavailable</option>
                    <option value="SHOP_CLOSED">Shop / Godown Closed</option>
                    <option value="CUSTOMER_REFUSED">Customer Refused Delivery</option>
                    <option value="PAYMENT_NOT_READY">COD Cash Not Ready</option>
                    <option value="ADDRESS_ISSUE">Address Unreachable</option>
                    <option value="VEHICLE_ISSUE">Vehicle Breakdown / Transit Issue</option>
                  </select>
                  <textarea
                    rows={2}
                    required
                    value={failRemarks}
                    onChange={(e) => setFailRemarks(e.target.value)}
                    placeholder="Reason details for dispatch team..."
                    className="w-full rounded-xl border border-gray-200 px-3 py-2 text-xs"
                  />
                  <button type="submit" disabled={busy} className="rounded-xl bg-danger px-4 py-2 text-xs font-semibold text-white hover:bg-red-700">
                    Log Failed Attempt
                  </button>
                </form>
              )}

              {/* Timeline */}
              <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
                <h3 className="font-display text-sm font-bold text-dark mb-3">Status History</h3>
                <ol className="space-y-2.5">
                  {(delivery.statusHistory || []).map((h, i) => (
                    <li key={i} className="border-l-2 border-emerald-200 pl-3 text-xs">
                      <p className="font-bold text-dark">{String(h.newStatus).replace(/_/g, ' ')}</p>
                      <p className="text-muted">{h.remarks}</p>
                      <p className="text-[11px] text-gray-400">{new Date(h.createdAt).toLocaleString()}</p>
                    </li>
                  ))}
                </ol>
              </div>
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
