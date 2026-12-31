import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Banknote,
  Calendar,
  CheckCircle2,
  CreditCard,
  Loader2,
  MapPin,
  Plus,
  ShieldCheck,
  Store,
  Truck,
} from 'lucide-react';
import Breadcrumb from '../../components/common/Breadcrumb';
import LoadingSpinner from '../../components/common/LoadingSpinner';
import EmptyState from '../../components/common/EmptyState';
import { ROUTES } from '../../constants/routes';
import { useCart } from '../../hooks/useCart';
import { addressService } from '../../services/addressService';
import { deliveryService } from '../../services/deliveryService';
import { checkoutService } from '../../services/checkoutService';
import { erpService } from '../../services/erpService';
import { paymentGatewayService } from '../../services/paymentGatewayService';
import { loadRazorpayCheckoutScript } from '../../utils/razorpayLoader';
import { formatCurrency, formatQuantity, formatUnitLabel } from '../../utils/currencyFormatter';
import { isValidIndianPin, isValidPhone } from '../../utils/validation';

const STEPS = [
  { id: 1, label: 'Address & Delivery' },
  { id: 2, label: 'Schedule & Payment' },
  { id: 3, label: 'Review Quote & Place Order' },
];

const EMPTY_ADDRESS = {
  addressType: 'BUSINESS',
  recipientName: '',
  phoneNumber: '',
  addressLine1: '',
  addressLine2: '',
  landmark: '',
  city: '',
  district: '',
  state: '',
  postalCode: '',
  country: 'India',
  isDefault: true,
};

export default function CheckoutPage() {
  const navigate = useNavigate();
  const { items, estimatedSubtotal, cartLoading, refreshServerCart } = useCart();

  const [step, setStep] = useState(1);
  const [addresses, setAddresses] = useState([]);
  const [addrLoading, setAddrLoading] = useState(true);
  const [showAddAddress, setShowAddAddress] = useState(false);
  const [newAddress, setNewAddress] = useState(EMPTY_ADDRESS);
  const [savingAddr, setSavingAddr] = useState(false);

  const [deliveryMethod, setDeliveryMethod] = useState('STANDARD');
  const [paymentMethod, setPaymentMethod] = useState('CASH_ON_DELIVERY');
  const [creditAccount, setCreditAccount] = useState(null);
  const [selectedAddressId, setSelectedAddressId] = useState(null);
  const [billingAddressId, setBillingAddressId] = useState(null);
  const [sameBillingAddress, setSameBillingAddress] = useState(true);

  const [serviceability, setServiceability] = useState(null);
  const [checkingPin, setCheckingPin] = useState(false);
  const [pinLookupInput, setPinLookupInput] = useState('');

  const [scheduledDeliveryDate, setScheduledDeliveryDate] = useState('');
  const [slots, setSlots] = useState([]);
  const [selectedSlotId, setSelectedSlotId] = useState(null);
  const [customerNotes, setCustomerNotes] = useState('');
  const [deliveryInstructions, setDeliveryInstructions] = useState('');

  const [quote, setQuote] = useState(null);
  const [quoteLoading, setQuoteLoading] = useState(false);
  const [placingOrder, setPlacingOrder] = useState(false);
  const [error, setError] = useState('');

  // Generate fresh idempotency key per quote/attempt so genuine retries don't double-order
  const [idempotencyKey, setIdempotencyKey] = useState(() =>
    typeof crypto !== 'undefined' && crypto.randomUUID
      ? crypto.randomUUID()
      : `idem-${Date.now()}-${Math.random().toString(16).slice(2)}`
  );

  const selectedAddress = useMemo(
    () => addresses.find((a) => a.id === selectedAddressId) || null,
    [addresses, selectedAddressId]
  );

  const loadAddresses = useCallback(async () => {
    setAddrLoading(true);
    try {
      const res = await addressService.listAddresses();
      const list = res?.data || [];
      setAddresses(list);
      if (list.length > 0) {
        const def = list.find((a) => a.default) || list[0];
        setSelectedAddressId((prev) => prev || def.id);
        setBillingAddressId((prev) => prev || def.id);
      }
    } catch (err) {
      setError(err?.message || 'Unable to load saved addresses.');
    } finally {
      setAddrLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAddresses();
    erpService.getMyCredit().then((c) => setCreditAccount(c)).catch(() => setCreditAccount(null));
  }, [loadAddresses]);

  useEffect(() => {
    if (deliveryMethod === 'SELF_PICKUP') {
      setServiceability({ serviceable: true, message: 'Self Pickup selected (Rs. 0 delivery charge).' });
      return;
    }
    if (!selectedAddress?.postalCode) {
      setServiceability(null);
      return;
    }
    let active = true;
    setCheckingPin(true);
    deliveryService
      .checkServiceability({
        postalCode: selectedAddress.postalCode,
        subtotal: estimatedSubtotal,
        deliveryDate: scheduledDeliveryDate || undefined,
      })
      .then((res) => {
        if (!active) return;
        setServiceability(res);
        setSlots(res?.availableSlots || []);
        if (!scheduledDeliveryDate && res?.earliestDeliveryDate) {
          setScheduledDeliveryDate(res.earliestDeliveryDate);
        }
        if (res?.availableSlots?.length > 0) {
          const firstAvail = res.availableSlots.find((s) => s.available);
          if (firstAvail) {
            setSelectedSlotId((prev) => prev || firstAvail.id);
          }
        }
      })
      .catch((err) => {
        if (active) setError(err?.message || 'Unable to verify delivery serviceability.');
      })
      .finally(() => {
        if (active) setCheckingPin(false);
      });
    return () => {
      active = false;
    };
  }, [selectedAddress?.postalCode, deliveryMethod, estimatedSubtotal, scheduledDeliveryDate]);

  const handleQuickPinCheck = async () => {
    if (!isValidIndianPin(pinLookupInput)) {
      setError('Enter a valid 6-digit Indian PIN code to check serviceability.');
      return;
    }
    setError('');
    setCheckingPin(true);
    try {
      const res = await deliveryService.checkServiceability({
        postalCode: pinLookupInput.trim(),
        subtotal: estimatedSubtotal,
      });
      setServiceability(res);
    } catch (err) {
      setError(err?.message || 'Failed to check PIN code serviceability.');
    } finally {
      setCheckingPin(false);
    }
  };

  const handleCreateAddress = async (e) => {
    e.preventDefault();
    setError('');
    if (!newAddress.recipientName.trim() || !newAddress.addressLine1.trim() || !newAddress.city.trim() || !newAddress.state.trim()) {
      setError('Recipient name, street address, city, and state are required.');
      return;
    }
    if (!isValidPhone(newAddress.phoneNumber)) {
      setError('Enter a valid phone number.');
      return;
    }
    if (!isValidIndianPin(newAddress.postalCode)) {
      setError('Enter a valid 6-digit Indian PIN code.');
      return;
    }
    setSavingAddr(true);
    try {
      const res = await addressService.createAddress(newAddress);
      const created = res?.data;
      setShowAddAddress(false);
      setNewAddress(EMPTY_ADDRESS);
      await loadAddresses();
      if (created?.id) setSelectedAddressId(created.id);
    } catch (err) {
      setError(err?.message || 'Failed to save new delivery address.');
    } finally {
      setSavingAddr(false);
    }
  };

  const handleGenerateQuote = async () => {
    setError('');
    if (deliveryMethod !== 'SELF_PICKUP') {
      if (!selectedAddressId) {
        setError('Select or add a delivery address first.');
        return;
      }
      if (!serviceability?.serviceable) {
        setError(serviceability?.message || 'Selected PIN code is not currently serviceable.');
        return;
      }
    }
    if (deliveryMethod === 'SCHEDULED' && (!scheduledDeliveryDate || !selectedSlotId)) {
      setError('Please pick both a delivery date and a delivery time slot.');
      return;
    }

    setQuoteLoading(true);
    try {
      const nextQuote = await checkoutService.generateQuote({
        addressId: deliveryMethod === 'SELF_PICKUP' && !selectedAddressId ? null : selectedAddressId,
        deliveryMethod,
        paymentMethod,
        scheduledDeliveryDate: scheduledDeliveryDate || null,
        deliverySlotId: deliveryMethod === 'SCHEDULED' ? selectedSlotId : null,
      });
      setQuote(nextQuote);
      setIdempotencyKey(
        typeof crypto !== 'undefined' && crypto.randomUUID
          ? crypto.randomUUID()
          : `idem-${Date.now()}-${Math.random().toString(16).slice(2)}`
      );
      setStep(3);
    } catch (err) {
      setError(err?.message || 'Unable to generate checkout quote.');
    } finally {
      setQuoteLoading(false);
    }
  };

  const handlePlaceOrder = async () => {
    if (!quote?.quoteToken) return;
    setError('');
    setPlacingOrder(true);
    try {
      const order = await checkoutService.placeOrder({
        quoteToken: quote.quoteToken,
        idempotencyKey,
        addressId: quote.deliveryAddress?.id || (deliveryMethod === 'SELF_PICKUP' ? null : selectedAddressId),
        billingAddressId: sameBillingAddress ? null : billingAddressId,
        deliveryMethod: quote.deliveryMethod,
        paymentMethod,
        scheduledDeliveryDate: quote.scheduledDeliveryDate || null,
        deliverySlotId: quote.deliverySlotId || null,
        customerNotes: customerNotes.trim() || null,
        deliveryInstructions: deliveryInstructions.trim() || null,
      });
      await refreshServerCart();

      if (paymentMethod === 'RAZORPAY_ONLINE') {
        try {
          const session = await paymentGatewayService.createRazorpayOrder(order.id);
          const Razorpay = await loadRazorpayCheckoutScript();
          const options = {
            key: session.razorpayKeyId,
            amount: session.amountInPaise,
            currency: session.currency || 'INR',
            name: session.businessName || 'Arun Wholesale Mandi',
            description: `Wholesale Order ${order.orderNumber}`,
            order_id: session.providerOrderId,
            prefill: {
              name: session.customerName || '',
              email: session.customerEmail || '',
              contact: session.customerPhone || '',
            },
            theme: { color: '#166534' },
            modal: {
              ondismiss: () => {
                navigate(`/payment/failed/${order.id}`, {
                  replace: true,
                  state: { reason: 'Razorpay checkout popup was closed before payment completion.' },
                });
              },
            },
            handler: async (resp) => {
              try {
                await paymentGatewayService.verifyRazorpayPayment({
                  orderId: order.id,
                  paymentId: session.paymentId,
                  razorpayOrderId: resp.razorpay_order_id,
                  razorpayPaymentId: resp.razorpay_payment_id,
                  razorpaySignature: resp.razorpay_signature,
                });
                navigate(`/payment/success/${order.id}`, { replace: true });
              } catch (verErr) {
                navigate(`/payment/failed/${order.id}`, {
                  replace: true,
                  state: { reason: verErr?.message || 'Payment verification failed.' },
                });
              }
            },
          };
          const rzp = new Razorpay(options);
          rzp.on('payment.failed', (failResp) => {
            navigate(`/payment/failed/${order.id}`, {
              replace: true,
              state: { reason: failResp?.error?.description || 'Payment failed.' },
            });
          });
          rzp.open();
          return;
        } catch (gwErr) {
          navigate(`/payment/failed/${order.id}`, {
            replace: true,
            state: { reason: gwErr?.message || 'Unable to launch Razorpay Checkout. Retry from My Orders.' },
          });
          return;
        }
      }

      navigate(`/orders/success/${encodeURIComponent(order.orderNumber)}`, {
        replace: true,
        state: { order },
      });
    } catch (err) {
      setError(err?.message || 'Order placement failed. Please verify your quote and stock.');
    } finally {
      setPlacingOrder(false);
    }
  };

  if (cartLoading || addrLoading) {
    return (
      <div className="mx-auto max-w-6xl px-4 py-12">
        <LoadingSpinner label="Preparing wholesale checkout..." />
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <EmptyState
          icon={Store}
          title="Your wholesale cart is empty"
          description="Add fresh wholesale vegetables to your cart before starting checkout."
          action={
            <Link
              to={ROUTES.PRODUCTS}
              className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
            >
              Browse Vegetables
            </Link>
          }
        />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <Breadcrumb items={[{ label: 'Wholesale Cart', to: ROUTES.CART }, { label: 'Checkout' }]} />

      <div className="border-b border-gray-200 pb-5">
        <h1 className="font-display text-3xl font-bold text-dark">Wholesale Checkout</h1>
        <p className="mt-1 text-sm text-muted">
          Verify serviceable delivery details, review server-calculated wholesale totals, and confirm Cash on Delivery.
        </p>

        {/* Stepper */}
        <ol className="mt-5 grid grid-cols-1 gap-3 sm:grid-cols-3">
          {STEPS.map((s) => {
            const active = step === s.id;
            const completed = step > s.id;
            return (
              <li
                key={s.id}
                className={`flex items-center gap-3 rounded-xl border px-4 py-3 text-sm font-semibold ${
                  active
                    ? 'border-primary bg-mint-bg text-primary'
                    : completed
                      ? 'border-emerald-200 bg-emerald-50/60 text-emerald-800'
                      : 'border-gray-200 bg-white text-muted'
                }`}
              >
                <span
                  className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full text-xs font-bold ${
                    active || completed ? 'bg-primary text-white' : 'bg-gray-200 text-gray-600'
                  }`}
                >
                  {completed ? '✓' : s.id}
                </span>
                <span>{s.label}</span>
              </li>
            );
          })}
        </ol>
      </div>

      {error && (
        <div role="alert" className="mt-5 flex items-start gap-2 rounded-2xl border border-red-200 bg-red-50 p-4 text-sm text-danger">
          <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      <div className="mt-6 grid grid-cols-1 gap-8 lg:grid-cols-12">
        <div className="space-y-6 lg:col-span-8">
          {/* Step 1: Delivery Method & Address */}
          {step === 1 && (
            <div className="space-y-6 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
              <div>
                <h2 className="font-display text-lg font-bold text-dark">1. Choose Fulfillment Option</h2>
                <div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-3">
                  {[
                    { id: 'STANDARD', title: 'Standard Wholesale Delivery', desc: 'Delivered to your warehouse or store', icon: Truck },
                    { id: 'SCHEDULED', title: 'Scheduled Slot Delivery', desc: 'Pick preferred mandi dispatch window', icon: Calendar },
                    { id: 'SELF_PICKUP', title: 'Mandi Self Pickup', desc: 'Collect directly at Rs. 0 delivery fee', icon: Store },
                  ].map((opt) => {
                    const Icon = opt.icon;
                    const chosen = deliveryMethod === opt.id;
                    return (
                      <button
                        key={opt.id}
                        type="button"
                        onClick={() => {
                          setDeliveryMethod(opt.id);
                          setQuote(null);
                        }}
                        className={`flex flex-col items-start rounded-xl border p-4 text-left transition ${
                          chosen ? 'border-primary bg-mint-bg ring-2 ring-primary/20' : 'border-gray-200 hover:border-emerald-300'
                        }`}
                      >
                        <Icon className={`h-5 w-5 ${chosen ? 'text-primary' : 'text-muted'}`} aria-hidden="true" />
                        <span className="mt-2 font-display text-sm font-bold text-dark">{opt.title}</span>
                        <span className="mt-0.5 text-xs text-muted">{opt.desc}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              {deliveryMethod !== 'SELF_PICKUP' ? (
                <div>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="font-display text-base font-bold text-dark">Select Delivery Address</h3>
                    <button
                      type="button"
                      onClick={() => setShowAddAddress((v) => !v)}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-mint-bg px-3 py-1.5 text-xs font-semibold text-primary hover:bg-emerald-100"
                    >
                      <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                      {showAddAddress ? 'Cancel' : 'Add New Address'}
                    </button>
                  </div>

                  {/* Quick PIN checker */}
                  <div className="mt-3 flex flex-wrap items-center gap-2 rounded-xl bg-surface p-3">
                    <MapPin className="h-4 w-4 text-primary" aria-hidden="true" />
                    <input
                      type="text"
                      value={pinLookupInput}
                      onChange={(e) => setPinLookupInput(e.target.value)}
                      placeholder="Check any 6-digit PIN code (e.g. 600092)"
                      maxLength={6}
                      className="flex-1 rounded-lg border border-gray-200 bg-white px-3 py-1.5 text-xs focus:border-primary focus:outline-none"
                    />
                    <button
                      type="button"
                      onClick={handleQuickPinCheck}
                      disabled={checkingPin}
                      className="rounded-lg bg-primary px-3 py-1.5 text-xs font-semibold text-white hover:bg-primary-dark"
                    >
                      Check PIN
                    </button>
                  </div>

                  {showAddAddress && (
                    <form onSubmit={handleCreateAddress} className="mt-4 grid grid-cols-1 gap-3 rounded-xl border border-emerald-200 bg-mint-bg/40 p-4 sm:grid-cols-2">
                      <input
                        type="text"
                        placeholder="Recipient / Buyer Name *"
                        value={newAddress.recipientName}
                        onChange={(e) => setNewAddress({ ...newAddress, recipientName: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="Phone (+919876543210) *"
                        value={newAddress.phoneNumber}
                        onChange={(e) => setNewAddress({ ...newAddress, phoneNumber: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="Address Line 1 *"
                        value={newAddress.addressLine1}
                        onChange={(e) => setNewAddress({ ...newAddress, addressLine1: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm sm:col-span-2"
                      />
                      <input
                        type="text"
                        placeholder="Landmark (Optional)"
                        value={newAddress.landmark}
                        onChange={(e) => setNewAddress({ ...newAddress, landmark: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="6-Digit PIN Code *"
                        maxLength={6}
                        value={newAddress.postalCode}
                        onChange={(e) => setNewAddress({ ...newAddress, postalCode: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="City *"
                        value={newAddress.city}
                        onChange={(e) => setNewAddress({ ...newAddress, city: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="State *"
                        value={newAddress.state}
                        onChange={(e) => setNewAddress({ ...newAddress, state: e.target.value })}
                        className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm"
                      />
                      <div className="sm:col-span-2 flex justify-end">
                        <button
                          type="submit"
                          disabled={savingAddr}
                          className="inline-flex items-center gap-2 rounded-xl bg-primary px-4 py-2 text-xs font-semibold text-white hover:bg-primary-dark"
                        >
                          {savingAddr && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                          Save Address
                        </button>
                      </div>
                    </form>
                  )}

                  {addresses.length === 0 ? (
                    <p className="mt-4 text-sm text-muted">No saved addresses yet. Add a delivery address above.</p>
                  ) : (
                    <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
                      {addresses.map((addr) => {
                        const selected = selectedAddressId === addr.id;
                        return (
                          <button
                            key={addr.id}
                            type="button"
                            onClick={() => setSelectedAddressId(addr.id)}
                            className={`rounded-xl border p-4 text-left transition ${
                              selected ? 'border-primary bg-mint-bg ring-2 ring-primary/20' : 'border-gray-200 hover:border-emerald-300'
                            }`}
                          >
                            <div className="flex items-center justify-between text-xs font-semibold">
                              <span className="text-primary">{addr.addressType}</span>
                              {addr.default && <span className="rounded-full bg-emerald-100 px-2 py-0.5 text-emerald-800">Default</span>}
                            </div>
                            <p className="mt-1 font-bold text-dark">{addr.recipientName}</p>
                            <p className="mt-0.5 text-xs text-muted">
                              {addr.addressLine1}, {addr.city}, {addr.state} - {addr.postalCode}
                            </p>
                            <p className="mt-1 text-xs text-muted">Phone: {addr.phoneNumber}</p>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              ) : (
                <div className="rounded-xl border border-emerald-200 bg-mint-bg p-4 text-sm text-emerald-950">
                  <p className="font-bold">Self Pickup Location</p>
                  <p className="mt-1 text-xs">
                    {serviceability?.selfPickupAddress ||
                      'Arun Wholesale Mandi Central Yard, Koyambedu Market Complex, Chennai - 600092'}
                  </p>
                </div>
              )}

              {serviceability && (
                <div
                  className={`rounded-xl border p-3.5 text-xs font-medium ${
                    serviceability.serviceable
                      ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
                      : 'border-red-200 bg-red-50 text-danger'
                  }`}
                >
                  {serviceability.message}
                </div>
              )}

              <div className="flex justify-end">
                <button
                  type="button"
                  onClick={() => {
                    if (deliveryMethod !== 'SELF_PICKUP' && (!selectedAddressId || !serviceability?.serviceable)) {
                      setError('Please select a serviceable delivery address or switch to Self Pickup.');
                      return;
                    }
                    setError('');
                    setStep(2);
                  }}
                  className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
                >
                  Continue to Schedule &amp; Payment
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </button>
              </div>
            </div>
          )}

          {/* Step 2: Schedule, Billing & COD Selection */}
          {step === 2 && (
            <div className="space-y-6 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
              <h2 className="font-display text-lg font-bold text-dark">2. Delivery Schedule &amp; Payment Method</h2>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-xs font-semibold text-dark">
                    {deliveryMethod === 'SELF_PICKUP' ? 'Preferred Pickup Date' : 'Preferred Delivery Date'}
                  </label>
                  <input
                    type="date"
                    value={scheduledDeliveryDate}
                    min={serviceability?.earliestDeliveryDate || undefined}
                    onChange={(e) => setScheduledDeliveryDate(e.target.value)}
                    className="mt-1.5 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
                  />
                </div>

                {deliveryMethod === 'SCHEDULED' && (
                  <div>
                    <label className="block text-xs font-semibold text-dark">Delivery Time Slot *</label>
                    <select
                      value={selectedSlotId || ''}
                      onChange={(e) => setSelectedSlotId(Number(e.target.value))}
                      className="mt-1.5 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm focus:border-primary focus:outline-none"
                    >
                      <option value="">Select slot</option>
                      {slots.map((slot) => (
                        <option key={slot.id} value={slot.id} disabled={!slot.available}>
                          {slot.label} ({slot.remainingCapacity} left)
                        </option>
                      ))}
                    </select>
                  </div>
                )}
              </div>

              {deliveryMethod !== 'SELF_PICKUP' && addresses.length > 0 && (
                <div>
                  <label className="inline-flex items-center gap-2 text-sm font-medium text-dark">
                    <input
                      type="checkbox"
                      checked={sameBillingAddress}
                      onChange={(e) => setSameBillingAddress(e.target.checked)}
                      className="h-4 w-4 rounded border-gray-300 text-primary"
                    />
                    Billing address is the same as delivery address
                  </label>

                  {!sameBillingAddress && (
                    <select
                      value={billingAddressId || ''}
                      onChange={(e) => setBillingAddressId(Number(e.target.value))}
                      className="mt-2 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                    >
                      {addresses.map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.recipientName} — {a.addressLine1}, {a.city} ({a.postalCode})
                        </option>
                      ))}
                    </select>
                  )}
                </div>
              )}

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-xs font-semibold text-dark">Order Notes (Optional)</label>
                  <textarea
                    rows={2}
                    value={customerNotes}
                    onChange={(e) => setCustomerNotes(e.target.value)}
                    placeholder="Packaging or crate handling preferences..."
                    className="mt-1.5 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-dark">Delivery Gate Instructions (Optional)</label>
                  <textarea
                    rows={2}
                    value={deliveryInstructions}
                    onChange={(e) => setDeliveryInstructions(e.target.value)}
                    placeholder="Dock number, store contact, unloading timings..."
                    className="mt-1.5 w-full rounded-xl border border-gray-200 px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div className="space-y-3">
                <label
                  className={`flex cursor-pointer items-start gap-3 rounded-xl border p-4 ${
                    paymentMethod === 'RAZORPAY_ONLINE'
                      ? 'border-primary bg-mint-bg'
                      : 'border-gray-200 bg-white'
                  }`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value="RAZORPAY_ONLINE"
                    checked={paymentMethod === 'RAZORPAY_ONLINE'}
                    onChange={() => setPaymentMethod('RAZORPAY_ONLINE')}
                    className="mt-1 h-4 w-4 text-primary"
                  />
                  <div className="flex items-center gap-3">
                    <CreditCard className="h-6 w-6 text-primary" aria-hidden="true" />
                    <div>
                      <p className="font-display text-sm font-bold text-dark">
                        Pay Online via Razorpay (UPI / Cards / NetBanking)
                      </p>
                      <p className="text-xs text-muted">
                        Instant Test-Mode or live gateway payment verification with immediate GST/Bill-of-Supply invoice.
                      </p>
                    </div>
                  </div>
                </label>

                <label
                  className={`flex cursor-pointer items-start gap-3 rounded-xl border p-4 ${
                    paymentMethod === 'CASH_ON_DELIVERY'
                      ? 'border-primary bg-mint-bg'
                      : 'border-gray-200 bg-white'
                  }`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value="CASH_ON_DELIVERY"
                    checked={paymentMethod === 'CASH_ON_DELIVERY'}
                    onChange={() => setPaymentMethod('CASH_ON_DELIVERY')}
                    className="mt-1 h-4 w-4 text-primary"
                  />
                  <div className="flex items-center gap-3">
                    <Banknote className="h-6 w-6 text-primary" aria-hidden="true" />
                    <div>
                      <p className="font-display text-sm font-bold text-dark">
                        Cash on Delivery (COD)
                      </p>
                      <p className="text-xs text-muted">
                        Pay in cash or settled wholesale terms upon delivery verification.
                      </p>
                    </div>
                  </div>
                </label>

                {creditAccount?.creditEnabled && creditAccount?.creditStatus === 'ACTIVE' && (
                  <label
                    className={`flex cursor-pointer items-start gap-3 rounded-xl border p-4 ${
                      paymentMethod === 'CREDIT'
                        ? 'border-primary bg-mint-bg'
                        : 'border-gray-200 bg-white'
                    }`}
                  >
                    <input
                      type="radio"
                      name="paymentMethod"
                      value="CREDIT"
                      checked={paymentMethod === 'CREDIT'}
                      onChange={() => setPaymentMethod('CREDIT')}
                      className="mt-1 h-4 w-4 text-primary"
                    />
                    <div className="flex-1">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <p className="font-display text-sm font-bold text-dark">
                          Wholesale Credit Terms ({creditAccount.creditPeriodDays} days)
                        </p>
                        <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-primary">
                          Available: {formatCurrency(creditAccount.availableCredit)}
                        </span>
                      </div>
                      <p className="mt-0.5 text-xs text-muted">
                        Credit Limit: {formatCurrency(creditAccount.creditLimit)} · Outstanding:{' '}
                        {formatCurrency(creditAccount.outstandingReceivables)}
                      </p>
                    </div>
                  </label>
                )}
              </div>

              <div className="flex flex-wrap justify-between gap-3">
                <button
                  type="button"
                  onClick={() => setStep(1)}
                  className="inline-flex items-center gap-2 rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-semibold text-dark"
                >
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                  Back
                </button>
                <button
                  type="button"
                  onClick={handleGenerateQuote}
                  disabled={quoteLoading}
                  className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60"
                >
                  {quoteLoading && <Loader2 className="h-4 w-4 animate-spin" />}
                  Verify Live Quote &amp; Review
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </button>
              </div>
            </div>
          )}

          {/* Step 3: Server Quote Review & Place Order */}
          {step === 3 && quote && (
            <div className="space-y-6 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="font-display text-lg font-bold text-dark">3. Final Server Quotation Review</h2>
                <span className="rounded-full bg-mint-bg px-3 py-1 text-xs font-bold text-primary">
                  Quote #{quote.quoteToken}
                </span>
              </div>

              {quote.blockingReasons?.length > 0 && (
                <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-danger">
                  {quote.blockingReasons.map((r, i) => (
                    <p key={i}>{r}</p>
                  ))}
                </div>
              )}

              <div className="divide-y divide-gray-100 rounded-xl border border-gray-200">
                {(quote.items || []).map((line) => (
                  <div key={line.productId} className="flex items-center justify-between gap-4 p-4 text-sm">
                    <div>
                      <p className="font-semibold text-dark">{line.productName}</p>
                      <p className="text-xs text-muted">
                        {formatQuantity(line.quantity, line.sellingUnit)} × {formatCurrency(line.applicableUnitPrice)}/{formatUnitLabel(line.sellingUnit)}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="font-bold text-primary">{formatCurrency(line.lineTotalWithTax)}</p>
                      {Number(line.lineDiscountAmount || 0) > 0 && (
                        <p className="text-xs text-emerald-700">Saved {formatCurrency(line.lineDiscountAmount)}</p>
                      )}
                    </div>
                  </div>
                ))}
              </div>

              <div className="flex flex-wrap justify-between gap-3">
                <button
                  type="button"
                  onClick={() => setStep(2)}
                  className="inline-flex items-center gap-2 rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-semibold text-dark"
                >
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                  Modify Schedule
                </button>
                <button
                  type="button"
                  onClick={handlePlaceOrder}
                  disabled={placingOrder || !quote.eligibleToPlaceOrder}
                  className="inline-flex items-center gap-2 rounded-xl bg-primary px-6 py-3 text-sm font-bold text-white shadow-sm hover:bg-primary-dark disabled:cursor-not-allowed disabled:bg-gray-300"
                >
                  {placingOrder ? (
                    <Loader2 className="h-4 w-4 animate-spin" />
                  ) : (
                    <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                  )}
                  {paymentMethod === 'RAZORPAY_ONLINE'
                    ? 'Proceed to Razorpay Online Payment'
                    : paymentMethod === 'CREDIT'
                      ? 'Confirm Wholesale Credit Order'
                      : 'Place Wholesale Order (COD)'}
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Right Sticky Summary */}
        <aside className="lg:col-span-4">
          <div className="sticky top-24 rounded-2xl border border-gray-200 bg-white p-6 shadow-xs">
            <h3 className="font-display text-lg font-bold text-dark">Checkout Totals</h3>
            <dl className="mt-4 space-y-2.5 border-b border-gray-100 pb-4 text-sm">
              <div className="flex justify-between">
                <dt className="text-muted">Items</dt>
                <dd className="font-semibold text-dark">{items.length}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-muted">Wholesale Subtotal</dt>
                <dd className="font-semibold text-dark">
                  {formatCurrency(quote ? quote.subtotal : estimatedSubtotal)}
                </dd>
              </div>
              {quote && Number(quote.discountAmount || 0) > 0 && (
                <div className="flex justify-between text-emerald-700">
                  <dt>Bulk Savings</dt>
                  <dd className="font-semibold">-{formatCurrency(quote.discountAmount)}</dd>
                </div>
              )}
              <div className="flex justify-between">
                <dt className="text-muted">Tax</dt>
                <dd className="font-semibold text-dark">
                  {formatCurrency(quote ? quote.taxAmount : 0)}
                </dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-muted">Delivery Charge</dt>
                <dd className="font-semibold text-dark">
                  {quote
                    ? Number(quote.deliveryCharge) === 0
                      ? 'FREE'
                      : formatCurrency(quote.deliveryCharge)
                    : serviceability?.serviceable
                      ? Number(serviceability.calculatedDeliveryCharge || 0) === 0
                        ? 'FREE'
                        : formatCurrency(serviceability.calculatedDeliveryCharge)
                      : 'Calculated next'}
                </dd>
              </div>
            </dl>
            <div className="mt-4 flex items-center justify-between">
              <span className="font-display text-base font-bold text-dark">
                {paymentMethod === 'RAZORPAY_ONLINE' ? 'Payable Online' : paymentMethod === 'CREDIT' ? 'Credit Order Total' : 'Payable Total (COD)'}
              </span>
              <span className="font-display text-2xl font-bold text-primary">
                {formatCurrency(quote ? quote.totalAmount : estimatedSubtotal)}
              </span>
            </div>
            <p className="mt-3 inline-flex items-center gap-1.5 text-xs text-muted">
              <ShieldCheck className="h-4 w-4 text-primary" aria-hidden="true" />
              Final totals are strictly verified by Arun Wholesale Mandi server before stock reservation.
            </p>
          </div>
        </aside>
      </div>
    </div>
  );
}
