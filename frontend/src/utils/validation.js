const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_REGEX = /^\+?[1-9]\d{6,14}$/;
const GST_REGEX = /^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$/;
const INDIAN_PIN_REGEX = /^[1-9][0-9]{5}$/;

export function isValidEmail(value) {
  return Boolean(value && EMAIL_REGEX.test(value.trim()));
}

export function normalizePhone(value = '') {
  return String(value).trim().replace(/[\s-]+/g, '');
}

export function isValidPhone(value) {
  const normalized = normalizePhone(value);
  return Boolean(normalized && PHONE_REGEX.test(normalized));
}

export function isValidGst(value) {
  if (!value || !value.trim()) return true;
  return GST_REGEX.test(value.trim().toUpperCase());
}

export function isValidIndianPin(value) {
  return Boolean(value && INDIAN_PIN_REGEX.test(value.trim()));
}

export function evaluatePasswordStrength(password = '') {
  if (!password) {
    return { score: 0, label: 'Empty', color: 'bg-gray-200', checks: {} };
  }

  const checks = {
    minLength: password.length >= 12,
    hasLower: /[a-z]/.test(password),
    hasUpper: /[A-Z]/.test(password),
    hasDigit: /\d/.test(password),
    hasSpecial: /[^A-Za-z0-9]/.test(password),
  };

  const score = Object.values(checks).filter(Boolean).length;
  if (!checks.minLength) {
    return { score: Math.min(score, 2), label: 'Too short (min 12 chars)', color: 'bg-danger', checks };
  }
  if (score <= 3) {
    return { score, label: 'Moderate', color: 'bg-accent', checks };
  }
  if (score === 4) {
    return { score, label: 'Strong', color: 'bg-secondary', checks };
  }
  return { score, label: 'Very Strong', color: 'bg-primary', checks };
}

/**
 * Prevents open redirect vulnerabilities by allowing only safe relative internal paths.
 */
export function sanitizeRedirectPath(candidate, fallback = '/') {
  if (typeof candidate !== 'string' || !candidate.startsWith('/')) {
    return fallback;
  }
  if (candidate.startsWith('//') || candidate.startsWith('/\\') || candidate.includes('://')) {
    return fallback;
  }
  return candidate;
}
