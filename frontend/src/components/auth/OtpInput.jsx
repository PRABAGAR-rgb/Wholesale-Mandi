import { useRef } from 'react';

/**
 * Accessible 6-digit OTP input supporting auto-focus, backspace/arrow navigation,
 * mobile numeric keyboard, and full multi-digit paste.
 */
export default function OtpInput({
  value = '',
  onChange,
  length = 6,
  disabled = false,
  hasError = false,
  label = 'Enter 6-digit verification code',
}) {
  const inputsRef = useRef([]);
  const digits = Array.from({ length }, (_, idx) => value[idx] || '');

  const emit = (nextArray) => {
    onChange(nextArray.join('').slice(0, length));
  };

  const handleDigitChange = (index, rawVal) => {
    const cleaned = rawVal.replace(/\D/g, '');
    if (!cleaned) {
      const next = [...digits];
      next[index] = '';
      emit(next);
      return;
    }

    if (cleaned.length > 1) {
      const pasted = cleaned.slice(0, length).split('');
      const next = Array.from({ length }, (_, i) => pasted[i] || digits[i] || '');
      emit(next);
      const focusIdx = Math.min(cleaned.length, length - 1);
      inputsRef.current[focusIdx]?.focus();
      return;
    }

    const next = [...digits];
    next[index] = cleaned;
    emit(next);
    if (index < length - 1) {
      inputsRef.current[index + 1]?.focus();
    }
  };

  const handleKeyDown = (index, e) => {
    if (e.key === 'Backspace') {
      if (!digits[index] && index > 0) {
        const next = [...digits];
        next[index - 1] = '';
        emit(next);
        inputsRef.current[index - 1]?.focus();
      } else {
        const next = [...digits];
        next[index] = '';
        emit(next);
      }
      e.preventDefault();
    } else if (e.key === 'ArrowLeft' && index > 0) {
      inputsRef.current[index - 1]?.focus();
    } else if (e.key === 'ArrowRight' && index < length - 1) {
      inputsRef.current[index + 1]?.focus();
    }
  };

  const handlePaste = (e) => {
    const text = e.clipboardData?.getData('text') || '';
    const cleaned = text.replace(/\D/g, '').slice(0, length);
    if (cleaned) {
      e.preventDefault();
      const next = Array.from({ length }, (_, i) => cleaned[i] || '');
      emit(next);
      const focusIdx = Math.min(cleaned.length, length - 1);
      inputsRef.current[focusIdx]?.focus();
    }
  };

  return (
    <fieldset disabled={disabled}>
      <legend className="block text-xs font-semibold text-dark sm:text-sm">{label}</legend>
      <div className="mt-2 flex items-center justify-between gap-2" onPaste={handlePaste}>
        {digits.map((digit, index) => (
          <input
            key={index}
            ref={(el) => {
              inputsRef.current[index] = el;
            }}
            type="text"
            inputMode="numeric"
            autoComplete={index === 0 ? 'one-time-code' : 'off'}
            maxLength={length}
            value={digit}
            disabled={disabled}
            autoFocus={index === 0}
            aria-label={`Digit ${index + 1} of ${length}`}
            onChange={(e) => handleDigitChange(index, e.target.value)}
            onKeyDown={(e) => handleKeyDown(index, e)}
            className={`h-12 w-11 rounded-xl border text-center font-mono text-lg font-bold text-dark transition focus:outline-none focus:ring-2 sm:h-13 sm:w-12 ${
              hasError
                ? 'border-danger focus:border-danger focus:ring-danger/20'
                : 'border-gray-200 focus:border-primary focus:ring-primary/20'
            } disabled:bg-gray-50`}
          />
        ))}
      </div>
    </fieldset>
  );
}
