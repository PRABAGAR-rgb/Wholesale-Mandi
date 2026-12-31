import { Minus, Plus } from 'lucide-react';
import { formatUnitLabel } from '../../utils/currencyFormatter';
import { stepQuantity, validateWholesaleQuantity } from '../../utils/quantityValidator';

export default function QuantitySelector({
  value,
  onChange,
  min = 1,
  step = 1,
  max = null,
  unit = 'KG',
  disabled = false,
  compact = false,
  id = 'wholesale-quantity-input',
}) {
  const numericMin = Number(min) || 1;
  const numericStep = Number(step) || 1;
  const unitLabel = formatUnitLabel(unit);

  const validation = validateWholesaleQuantity({
    quantity: value,
    minimumOrderQuantity: numericMin,
    quantityIncrement: numericStep,
    availableStock: max,
  });

  const handleStep = (direction) => {
    if (disabled) return;
    const base = Number(value) || numericMin;
    let next = stepQuantity(base, numericStep, direction);
    if (direction < 0 && next < numericMin) {
      next = numericMin;
    }
    if (direction > 0 && max !== null && max !== undefined && next > Number(max)) {
      next = Number(max);
    }
    onChange(next);
  };

  const handleInputChange = (event) => {
    const raw = event.target.value;
    if (raw === '') {
      onChange('');
      return;
    }
    const parsed = Number(raw);
    if (Number.isNaN(parsed) || parsed < 0) {
      return;
    }
    onChange(raw);
  };

  return (
    <div className="space-y-1.5">
      <div className="flex flex-wrap items-center gap-2">
        <div className="inline-flex items-center overflow-hidden rounded-xl border border-gray-300 bg-white shadow-xs">
          <button
            type="button"
            onClick={() => handleStep(-1)}
            disabled={disabled || (Number(value) || 0) <= numericMin}
            aria-label="Decrease quantity"
            className="flex h-10 w-10 items-center justify-center border-r border-gray-200 text-dark transition hover:bg-mint-bg disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Minus className="h-4 w-4" aria-hidden="true" />
          </button>

          <label htmlFor={id} className="sr-only">
            Quantity in {unitLabel}
          </label>
          <input
            id={id}
            type="number"
            inputMode="decimal"
            min={numericMin}
            step={numericStep}
            max={max ?? undefined}
            value={value}
            disabled={disabled}
            onChange={handleInputChange}
            className={`${
              compact ? 'w-16' : 'w-24'
            } h-10 border-0 bg-transparent px-2 text-center text-sm font-semibold text-dark focus:outline-none disabled:bg-gray-50`}
          />

          <button
            type="button"
            onClick={() => handleStep(1)}
            disabled={
              disabled ||
              (max !== null && max !== undefined && (Number(value) || 0) >= Number(max))
            }
            aria-label="Increase quantity"
            className="flex h-10 w-10 items-center justify-center border-l border-gray-200 text-dark transition hover:bg-mint-bg disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        <span className="text-sm font-medium text-muted">{unitLabel}</span>
      </div>

      {!compact && (
        <p className="text-xs text-muted">
          Minimum order: <span className="font-semibold text-dark">{numericMin} {unitLabel}</span> · Step:{' '}
          <span className="font-semibold text-dark">{numericStep} {unitLabel}</span>
        </p>
      )}

      {!validation.valid && (
        <p role="alert" className="text-xs font-medium text-danger">
          {validation.message}
        </p>
      )}
    </div>
  );
}
