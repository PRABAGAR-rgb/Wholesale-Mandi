export function formatCurrency(amount, options = {}) {
  const numeric = Number(amount);
  if (Number.isNaN(numeric)) {
    return '₹0.00';
  }
  const { minimumFractionDigits = 2, maximumFractionDigits = 2 } = options;
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits,
    maximumFractionDigits,
  }).format(numeric);
}

export function formatUnitLabel(unit) {
  const map = {
    KG: 'kg',
    GRAM: 'g',
    TONNE: 'tonne',
    PIECE: 'piece',
    BAG: 'bag',
    CRATE: 'crate',
    BUNCH: 'bunch',
    BOX: 'box',
  };
  return map[unit] || (unit ? String(unit).toLowerCase() : 'unit');
}

export function formatQuantity(quantity, unit) {
  const numeric = Number(quantity);
  if (Number.isNaN(numeric)) {
    return `0 ${formatUnitLabel(unit)}`;
  }
  const formatted = Number.isInteger(numeric)
    ? String(numeric)
    : numeric.toFixed(3).replace(/\.?0+$/, '');
  return unit ? `${formatted} ${formatUnitLabel(unit)}` : formatted;
}
