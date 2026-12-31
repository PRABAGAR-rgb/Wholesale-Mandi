import { evaluatePasswordStrength } from '../../utils/validation';

export default function PasswordStrength({ password }) {
  const { score, label, color, checks } = evaluatePasswordStrength(password);
  if (!password) return null;

  return (
    <div className="mt-2 space-y-1.5">
      <div className="flex items-center justify-between text-xs">
        <span className="text-muted">Password strength</span>
        <span className="font-semibold text-dark">{label}</span>
      </div>
      <div className="grid grid-cols-5 gap-1">
        {[1, 2, 3, 4, 5].map((bar) => (
          <div
            key={bar}
            className={`h-1.5 rounded-full transition-colors ${
              bar <= score ? color : 'bg-gray-200'
            }`}
          />
        ))}
      </div>
      <p className="text-[11px] text-muted">
        Use at least 12 characters
        {checks.hasUpper && checks.hasLower && checks.hasDigit ? '' : ' with uppercase, lowercase, and numbers'}.
      </p>
    </div>
  );
}
