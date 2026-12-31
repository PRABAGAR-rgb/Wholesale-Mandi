const VARIANT_CLASSES = {
  green: 'bg-emerald-50 text-primary border-emerald-200',
  solidGreen: 'bg-primary text-white border-primary',
  amber: 'bg-amber-50 text-amber-800 border-amber-200',
  red: 'bg-red-50 text-danger border-red-200',
  gray: 'bg-gray-100 text-gray-700 border-gray-200',
  organic: 'bg-emerald-600 text-white border-emerald-600',
};

export default function Badge({ children, variant = 'green', className = '' }) {
  const classes = VARIANT_CLASSES[variant] || VARIANT_CLASSES.green;
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${classes} ${className}`}
    >
      {children}
    </span>
  );
}
