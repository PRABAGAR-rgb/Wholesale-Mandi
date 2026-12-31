import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, KeyRound, Loader2, MapPin, Navigation, RefreshCw, ShieldCheck, Truck } from 'lucide-react';
import { MapContainer, Marker, Popup, TileLayer } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import L from 'leaflet';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { CUSTOMER_NAV } from '../../components/dashboard/dashboardNavConfig';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import ErrorMessage from '../../components/common/ErrorMessage';
import OrderStatusBadge from '../../components/orders/OrderStatusBadge';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';

// Fix default marker icon lookup in Vite builds cleanly
delete L.Icon.Default.prototype._getIconUrl;
L.Icon.Default.mergeOptions({
  iconRetinaUrl: 'https://unpkg.com/leaflet@1.9.4/dist/images/marker-icon-2x.png',
  iconUrl: 'https://unpkg.com/leaflet@1.9.4/dist/images/marker-icon.png',
  shadowUrl: 'https://unpkg.com/leaflet@1.9.4/dist/images/marker-shadow.png',
});

export default function OrderTracking() {
  const { orderNumber } = useParams();
  const [tracking, setTracking] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [otpData, setOtpData] = useState(null);
  const [generatingOtp, setGeneratingOtp] = useState(false);

  const loadTracking = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await deliveryOpsService.trackByOrderNumber(orderNumber);
      setTracking(data);
    } catch (err) {
      setError(err?.message || 'Unable to load order tracking details.');
    } finally {
      setLoading(false);
    }
  }, [orderNumber]);

  useEffect(() => {
    loadTracking();
  }, [loadTracking]);

  const handleGenerateOtp = async () => {
    if (!tracking?.orderId) return;
    setGeneratingOtp(true);
    setError('');
    try {
      const res = await deliveryOpsService.generateCustomerDeliveryOtp(tracking.orderId);
      setOtpData(res);
      loadTracking();
    } catch (err) {
      setError(err?.message || 'Unable to generate delivery OTP right now.');
    } finally {
      setGeneratingOtp(false);
    }
  };

  const hasCoords = tracking?.latestLocation?.latitude != null && tracking?.latestLocation?.longitude != null;
  const center = hasCoords
    ? [Number(tracking.latestLocation.latitude), Number(tracking.latestLocation.longitude)]
    : [13.0694, 80.1948]; // Default Koyambedu Mandi yard coordinates

  return (
    <DashboardLayout
      title={`Track Order ${orderNumber}`}
      roleLabel="Wholesale Buyer"
      breadcrumbs={[{ label: 'My Orders', to: ROUTES.CUSTOMER_ORDERS }, { label: `Track ${orderNumber}` }]}
      navItems={CUSTOMER_NAV}
    >
      {loading ? (
        <LoadingSpinner label="Fetching real-time shipment telemetry..." />
      ) : error ? (
        <ErrorMessage message={error} onRetry={loadTracking} />
      ) : tracking ? (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <Link
              to={`/orders/${encodeURIComponent(tracking.orderNumber)}`}
              className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline"
            >
              <ArrowLeft className="h-4 w-4" /> Order Summary
            </Link>
            <button
              type="button"
              onClick={loadTracking}
              className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 bg-white px-3.5 py-2 text-xs font-semibold text-dark hover:bg-gray-50"
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh Status
            </button>
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <div className="space-y-6 lg:col-span-7">
              {/* Header Card */}
              <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <p className="text-xs text-muted">Tracking Number</p>
                    <h2 className="font-display text-xl font-bold text-dark">
                      {tracking.deliveryTrackingNumber || 'Dispatch Pending'}
                    </h2>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <OrderStatusBadge status={tracking.deliveryStatus || tracking.orderStatus} />
                    <OrderStatusBadge status={tracking.paymentStatus} />
                  </div>
                </div>

                <div className="grid grid-cols-1 gap-3 rounded-xl bg-surface p-4 text-xs sm:grid-cols-2">
                  <div>
                    <span className="font-semibold text-muted">Delivery Partner</span>
                    <p className="mt-0.5 font-bold text-dark">{tracking.deliveryPartnerName || 'Awaiting Assignment'}</p>
                    {tracking.deliveryPartnerVehicle && <p className="text-muted">{tracking.deliveryPartnerVehicle}</p>}
                  </div>
                  <div>
                    <span className="font-semibold text-muted">Scheduled Slot / ETA</span>
                    <p className="mt-0.5 font-bold text-dark">{tracking.deliverySlotLabel || 'Standard Wholesale Dispatch'}</p>
                    {tracking.estimatedDeliveryTime && (
                      <p className="text-muted">ETA: {new Date(tracking.estimatedDeliveryTime).toLocaleString()}</p>
                    )}
                  </div>
                </div>
              </div>

              {/* Leaflet Live Location Map */}
              <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-xs">
                <div className="flex items-center justify-between border-b border-gray-100 px-5 py-3">
                  <div className="flex items-center gap-2 text-sm font-bold text-dark">
                    <Navigation className="h-4 w-4 text-primary" />
                    {hasCoords ? 'Partner Live Location' : 'Arun Wholesale Mandi Dispatch Hub'}
                  </div>
                  {hasCoords && (
                    <span className="text-xs text-muted">
                      Updated {new Date(tracking.latestLocation.recordedAt).toLocaleTimeString()}
                    </span>
                  )}
                </div>
                <div className="h-72 w-full">
                  <MapContainer center={center} zoom={hasCoords ? 14 : 12} scrollWheelZoom={false} className="h-full w-full z-0">
                    <TileLayer
                      attribution='&copy; OpenStreetMap contributors'
                      url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
                    />
                    <Marker position={center}>
                      <Popup>
                        {hasCoords
                          ? `${tracking.deliveryPartnerName || 'Delivery Partner'} is here`
                          : 'Arun Wholesale Mandi Dispatch Yard'}
                      </Popup>
                    </Marker>
                  </MapContainer>
                </div>
              </div>
            </div>

            <div className="space-y-6 lg:col-span-5">
              {/* Customer-Only Delivery OTP Card */}
              <div className="rounded-2xl border border-emerald-200 bg-mint-bg p-6 shadow-xs space-y-3">
                <div className="flex items-center gap-2">
                  <KeyRound className="h-5 w-5 text-primary" />
                  <h3 className="font-display text-base font-bold text-dark">Delivery Handover OTP</h3>
                </div>
                <p className="text-xs text-muted">
                  Only share this 6-digit confirmation code with your assigned delivery partner at the time of physical delivery acceptance.
                </p>

                {otpData?.otp ? (
                  <div className="rounded-xl border border-emerald-300 bg-white p-4 text-center">
                    <p className="text-xs font-semibold text-muted">Your Private Delivery OTP</p>
                    <p className="mt-1 font-mono text-3xl font-extrabold tracking-widest text-primary">
                      {otpData.otp}
                    </p>
                    <p className="mt-1 text-[11px] text-muted">
                      Expires at {new Date(otpData.expiresAt).toLocaleTimeString()}
                    </p>
                  </div>
                ) : tracking.otpActive ? (
                  <div className="rounded-xl border border-emerald-200 bg-white p-3 text-xs text-emerald-900">
                    An active OTP was emailed to your registered inbox (expires{' '}
                    {tracking.otpExpiresAt ? new Date(tracking.otpExpiresAt).toLocaleTimeString() : 'soon'}).
                  </div>
                ) : null}

                {tracking.deliveryStatus && tracking.deliveryStatus !== 'DELIVERED' && tracking.deliveryStatus !== 'CANCELLED' && (
                  <button
                    type="button"
                    onClick={handleGenerateOtp}
                    disabled={generatingOtp}
                    className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-4 py-2.5 text-xs font-semibold text-white hover:bg-primary-dark disabled:opacity-60"
                  >
                    {generatingOtp ? <Loader2 className="h-4 w-4 animate-spin" /> : <ShieldCheck className="h-4 w-4" />}
                    {tracking.otpActive ? 'Resend & Display Fresh Delivery OTP' : 'Generate Delivery Confirmation OTP'}
                  </button>
                )}
              </div>

              {/* Delivery Timeline */}
              <div className="rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
                <div className="flex items-center gap-2 mb-4">
                  <Truck className="h-4 w-4 text-primary" />
                  <h3 className="font-display text-base font-bold text-dark">Shipment Timeline</h3>
                </div>
                {(!tracking.timeline || tracking.timeline.length === 0) ? (
                  <p className="text-xs text-muted">Shipment record will appear once dispatch preparation begins.</p>
                ) : (
                  <ol className="space-y-3">
                    {tracking.timeline.map((step, idx) => (
                      <li key={idx} className="border-l-2 border-emerald-300 pl-3 text-xs">
                        <p className="font-bold text-dark">{String(step.newStatus).replace(/_/g, ' ')}</p>
                        <p className="text-muted">{step.remarks}</p>
                        <p className="text-[11px] text-gray-400">{new Date(step.createdAt).toLocaleString()}</p>
                      </li>
                    ))}
                  </ol>
                )}
              </div>

              {tracking.invoiceId && (
                <Link
                  to={`/customer/invoices/${tracking.invoiceId}`}
                  className="flex items-center justify-center gap-2 rounded-xl border border-emerald-200 bg-white p-3 text-xs font-semibold text-primary hover:bg-mint-bg"
                >
                  <MapPin className="h-4 w-4" /> View Invoice {tracking.invoiceNumber}
                </Link>
              )}
            </div>
          </div>
        </div>
      ) : null}
    </DashboardLayout>
  );
}
