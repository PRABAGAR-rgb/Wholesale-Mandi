import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, ArrowRight, CheckCircle2, Loader2 } from 'lucide-react';
import AuthLayout from '../../components/auth/AuthLayout';
import AuthError from '../../components/auth/AuthError';
import PasswordInput from '../../components/auth/PasswordInput';
import PasswordStrength from '../../components/auth/PasswordStrength';
import { authService } from '../../services/authService';
import { BUSINESS_TYPE_OPTIONS } from '../../constants/roles';
import { ROUTES } from '../../constants/routes';
import { isValidEmail, isValidGst, isValidPhone, normalizePhone } from '../../utils/validation';

const STEPS = ['Personal Info', 'Business Info', 'Password', 'Review & Submit'];

export default function CustomerRegister() {
  const [step, setStep] = useState(0);
  const [form, setForm] = useState({
    fullName: '',
    email: '',
    phoneNumber: '',
    businessName: '',
    businessType: 'RETAILER',
    gstNumber: '',
    password: '',
    confirmPassword: '',
    termsAccepted: false,
  });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState(null);

  const updateField = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setErrors((prev) => ({ ...prev, [field]: '' }));
  };

  const validateStep = (targetStep) => {
    const nextErrors = {};
    if (targetStep === 0) {
      if (!form.fullName.trim() || form.fullName.trim().length < 2) {
        nextErrors.fullName = 'Full name is required (at least 2 characters).';
      }
      if (!isValidEmail(form.email)) {
        nextErrors.email = 'Please enter a valid email address.';
      }
      if (!isValidPhone(form.phoneNumber)) {
        nextErrors.phoneNumber = 'Enter a valid phone number (7-15 digits, e.g. +919876543210).';
      }
    } else if (targetStep === 1) {
      if (!form.businessName.trim() || form.businessName.trim().length < 2) {
        nextErrors.businessName = 'Business name is required.';
      }
      if (!isValidGst(form.gstNumber)) {
        nextErrors.gstNumber = 'Invalid Indian GSTIN format (15 characters).';
      }
    } else if (targetStep === 2) {
      if (form.password.length < 12) {
        nextErrors.password = 'Password must be at least 12 characters.';
      }
      if (form.password !== form.confirmPassword) {
        nextErrors.confirmPassword = 'Passwords do not match.';
      }
    } else if (targetStep === 3) {
      if (!form.termsAccepted) {
        nextErrors.termsAccepted = 'You must accept the terms and conditions.';
      }
    }
    setErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  };

  const handleNext = () => {
    if (validateStep(step)) {
      setStep((s) => Math.min(s + 1, STEPS.length - 1));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting || !validateStep(3)) return;
    setServerError('');
    setSubmitting(true);
    try {
      const response = await authService.registerCustomer({
        ...form,
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        phoneNumber: normalizePhone(form.phoneNumber),
        businessName: form.businessName.trim(),
        gstNumber: form.gstNumber.trim().toUpperCase(),
      });
      setResult(response.data);
    } catch (err) {
      if (err?.fieldErrors) {
        setErrors((prev) => ({ ...prev, ...err.fieldErrors }));
      }
      setServerError(err?.message || 'Registration failed. Please check your details.');
    } finally {
      setSubmitting(false);
    }
  };

  if (result) {
    return (
      <AuthLayout showSplitHero={false}>
        <div className="rounded-2xl border border-emerald-200 bg-white p-8 text-center shadow-sm">
          <CheckCircle2 className="mx-auto h-12 w-12 text-secondary" aria-hidden="true" />
          <h1 className="mt-4 font-display text-2xl font-bold text-dark">
            Customer Account Created
          </h1>
          <p className="mt-2 text-sm text-muted">
            Your registration for <strong>{result.email}</strong> has been saved with{' '}
            <strong>{result.accountStatus}</strong> status.
          </p>
          <p className="mt-3 rounded-xl bg-mint-bg p-3 text-xs text-primary">
            {result.verificationEmailDispatched
              ? 'We dispatched a verification email. Please open the link and confirm your email address to activate your account.'
              : 'Email verification is required to activate your account. (Local SMTP mail delivery is currently disabled in server configuration.)'}
          </p>
          <div className="mt-6 flex flex-wrap justify-center gap-3">
            <Link
              to={ROUTES.LOGIN}
              className="rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark"
            >
              Go to Login
            </Link>
            <Link
              to={`${ROUTES.VERIFY_EMAIL}?email=${encodeURIComponent(result.email)}&sent=1`}
              className="rounded-xl border border-emerald-200 px-5 py-2.5 text-sm font-semibold text-primary hover:bg-mint-bg"
            >
              Verify Email OTP
            </Link>
          </div>
        </div>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout showSplitHero={false}>
      <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex items-center justify-between">
          <Link
            to={ROUTES.REGISTER}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            Change Account Type
          </Link>
          <span className="rounded-full bg-mint-bg px-3 py-1 text-xs font-semibold text-primary">
            Customer Registration
          </span>
        </div>

        <h1 className="mt-4 font-display text-2xl font-bold text-dark">
          Register as a Wholesale Buyer
        </h1>

        {/* Step Progress */}
        <ol className="mt-5 grid grid-cols-4 gap-2">
          {STEPS.map((label, idx) => (
            <li key={label}>
              <button
                type="button"
                disabled={idx > step}
                onClick={() => idx < step && setStep(idx)}
                className={`w-full rounded-xl border px-2 py-2 text-left text-[11px] font-semibold transition ${
                  idx === step
                    ? 'border-primary bg-mint-bg text-primary'
                    : idx < step
                    ? 'border-emerald-200 bg-white text-dark hover:bg-mint-bg/40 cursor-pointer'
                    : 'border-gray-100 bg-gray-50 text-muted cursor-not-allowed'
                }`}
              >
                <span className="block text-[10px] opacity-75">Step {idx + 1}</span>
                <span className="truncate block">{label}</span>
              </button>
            </li>
          ))}
        </ol>

        <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
          <AuthError message={serverError} />

          {step === 0 && (
            <>
              <div>
                <label htmlFor="cust-fullname" className="block text-xs font-semibold text-dark sm:text-sm">
                  Full Name
                </label>
                <input
                  id="cust-fullname"
                  type="text"
                  value={form.fullName}
                  onChange={(e) => updateField('fullName', e.target.value)}
                  placeholder="Arun Kumar"
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
                {errors.fullName && <p className="mt-1 text-xs text-danger">{errors.fullName}</p>}
              </div>
              <div>
                <label htmlFor="cust-email" className="block text-xs font-semibold text-dark sm:text-sm">
                  Email Address
                </label>
                <input
                  id="cust-email"
                  type="email"
                  value={form.email}
                  onChange={(e) => updateField('email', e.target.value)}
                  placeholder="buyer@hotel.com"
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
                {errors.email && <p className="mt-1 text-xs text-danger">{errors.email}</p>}
              </div>
              <div>
                <label htmlFor="cust-phone" className="block text-xs font-semibold text-dark sm:text-sm">
                  Phone Number
                </label>
                <input
                  id="cust-phone"
                  type="tel"
                  value={form.phoneNumber}
                  onChange={(e) => updateField('phoneNumber', e.target.value)}
                  placeholder="+919876543210"
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
                {errors.phoneNumber && <p className="mt-1 text-xs text-danger">{errors.phoneNumber}</p>}
              </div>
            </>
          )}

          {step === 1 && (
            <>
              <div>
                <label htmlFor="cust-bizname" className="block text-xs font-semibold text-dark sm:text-sm">
                  Business Name
                </label>
                <input
                  id="cust-bizname"
                  type="text"
                  value={form.businessName}
                  onChange={(e) => updateField('businessName', e.target.value)}
                  placeholder="Green Leaf Supermarket"
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
                {errors.businessName && <p className="mt-1 text-xs text-danger">{errors.businessName}</p>}
              </div>
              <div>
                <label htmlFor="cust-biztype" className="block text-xs font-semibold text-dark sm:text-sm">
                  Business Type
                </label>
                <select
                  id="cust-biztype"
                  value={form.businessType}
                  onChange={(e) => updateField('businessType', e.target.value)}
                  className="mt-1.5 w-full rounded-xl border border-gray-200 bg-white px-3.5 py-2.5 text-sm focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                >
                  {BUSINESS_TYPE_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="cust-gst" className="block text-xs font-semibold text-dark sm:text-sm">
                  GST Number (Optional)
                </label>
                <input
                  id="cust-gst"
                  type="text"
                  value={form.gstNumber}
                  onChange={(e) => updateField('gstNumber', e.target.value)}
                  placeholder="29ABCDE1234F1Z5"
                  className="mt-1.5 w-full rounded-xl border border-gray-200 px-3.5 py-2.5 text-sm uppercase focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
                {errors.gstNumber && <p className="mt-1 text-xs text-danger">{errors.gstNumber}</p>}
              </div>
            </>
          )}

          {step === 2 && (
            <>
              <div>
                <PasswordInput
                  id="cust-password"
                  name="password"
                  label="Password (min 12 characters)"
                  value={form.password}
                  onChange={(e) => updateField('password', e.target.value)}
                  autoComplete="new-password"
                  error={errors.password}
                />
                <PasswordStrength password={form.password} />
              </div>
              <PasswordInput
                id="cust-confirm"
                name="confirmPassword"
                label="Confirm Password"
                value={form.confirmPassword}
                onChange={(e) => updateField('confirmPassword', e.target.value)}
                autoComplete="new-password"
                error={errors.confirmPassword}
              />
            </>
          )}

          {step === 3 && (
            <div className="space-y-4">
              <div className="space-y-2 rounded-xl bg-mint-bg/60 p-4 text-xs sm:text-sm">
                <div className="flex justify-between">
                  <span className="text-muted">Name</span>
                  <span className="font-semibold text-dark">{form.fullName}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-muted">Email</span>
                  <span className="font-semibold text-dark">{form.email}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-muted">Phone</span>
                  <span className="font-semibold text-dark">{form.phoneNumber}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-muted">Business</span>
                  <span className="font-semibold text-dark">
                    {form.businessName} ({form.businessType})
                  </span>
                </div>
              </div>

              <label className="flex items-start gap-2.5 text-xs text-dark sm:text-sm">
                <input
                  type="checkbox"
                  checked={form.termsAccepted}
                  onChange={(e) => updateField('termsAccepted', e.target.checked)}
                  className="mt-1 h-4 w-4 rounded border-gray-300 text-primary focus:ring-primary"
                />
                <span>I accept the FreshBulk Terms &amp; Conditions and Privacy Policy.</span>
              </label>
              {errors.termsAccepted && <p className="text-xs text-danger">{errors.termsAccepted}</p>}
            </div>
          )}

          <div className="flex items-center justify-between pt-4">
            {step > 0 ? (
              <button
                type="button"
                onClick={() => setStep((s) => s - 1)}
                className="inline-flex items-center gap-1.5 rounded-xl border border-gray-200 px-4 py-2 text-sm font-semibold text-dark hover:bg-gray-50 cursor-pointer"
              >
                <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                Back
              </button>
            ) : (
              <span />
            )}

            {step < STEPS.length - 1 ? (
              <button
                type="button"
                onClick={handleNext}
                className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark cursor-pointer"
              >
                Next
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </button>
            ) : (
              <button
                type="submit"
                disabled={submitting}
                className="inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-white hover:bg-primary-dark disabled:opacity-60 cursor-pointer"
              >
                {submitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                {submitting ? 'Creating Account...' : 'Submit Registration'}
              </button>
            )}
          </div>
        </form>
      </div>
    </AuthLayout>
  );
}
