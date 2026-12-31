import { Link } from 'react-router-dom';

const VARIANT_CLASSES = {
  primary:
    'bg-primary text-white hover:bg-primary-dark focus-visible:ring-primary shadow-sm',
  secondary:
    'bg-secondary text-white hover:bg-green-600 focus-visible:ring-secondary shadow-sm',
  outline:
    'border border-primary text-primary bg-white hover:bg-mint-bg focus-visible:ring-primary',
  ghost:
    'text-dark hover:bg-mint-bg hover:text-primary focus-visible:ring-primary',
  amber:
    'bg-accent text-white hover:bg-amber-600 focus-visible:ring-accent shadow-sm',
  danger:
    'bg-danger text-white hover:bg-red-700 focus-visible:ring-danger shadow-sm',
};

const SIZE_CLASSES = {
  sm: 'px-3.5 py-2 text-sm',
  md: 'px-5 py-2.5 text-sm sm:text-base',
  lg: 'px-6 py-3 text-base',
};

/**
 * Reusable accessible button supporting router links and native button elements.
 */
export default function Button({
  children,
  to,
  variant = 'primary',
  size = 'md',
  className = '',
  type = 'button',
  loading = false,
  disabled = false,
  ...props
}) {
  const baseClasses =
    'inline-flex items-center justify-center gap-2 rounded-xl font-semibold transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer';

  const classes = `${baseClasses} ${VARIANT_CLASSES[variant] || VARIANT_CLASSES.primary} ${SIZE_CLASSES[size] || SIZE_CLASSES.md} ${className}`.trim();

  if (to) {
    return (
      <Link to={to} className={classes} {...props}>
        {children}
      </Link>
    );
  }

  return (
    <button
      type={type}
      disabled={disabled || loading}
      className={classes}
      {...props}
    >
      {children}
    </button>
  );
}
