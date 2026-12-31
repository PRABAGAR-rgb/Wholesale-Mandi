const SCALE = 1000;

export function toScaledInt(value) {
  const parsed = Number(value);
  if (!Number.isFinite(parsed)) {
    return 0;
  }
  return Math.round(parsed * SCALE);
}

export function fromScaledInt(scaled) {
  return Number((scaled / SCALE).toFixed(3));
}

export function stepQuantity(current, increment, direction = 1) {
  const curScaled = toScaledInt(current);
  const incScaled = Math.max(1, toScaledInt(increment || 1));
  const nextScaled = direction >= 0 ? curScaled + incScaled : curScaled - incScaled;
  return fromScaledInt(Math.max(0, nextScaled));
}

export function validateWholesaleQuantity({
  quantity,
  minimumOrderQuantity = 1,
  quantityIncrement = 1,
  availableStock = null,
}) {
  if (quantity === '' || quantity === null || quantity === undefined) {
    return { valid: false, message: 'Please enter a wholesale quantity.' };
  }

  const numeric = Number(quantity);
  if (!Number.isFinite(numeric) || numeric <= 0) {
    return { valid: false, message: 'Quantity must be greater than zero.' };
  }

  const qScaled = toScaledInt(numeric);
  const minScaled = Math.max(1, toScaledInt(minimumOrderQuantity));
  const incScaled = Math.max(1, toScaledInt(quantityIncrement));

  if (qScaled < minScaled) {
    return {
      valid: false,
      message: `Minimum order quantity is ${fromScaledInt(minScaled)}.`,
    };
  }

  const offset = qScaled - minScaled;
  if (offset % incScaled !== 0) {
    return {
      valid: false,
      message: `Quantity must increase in steps of ${fromScaledInt(incScaled)} starting from ${fromScaledInt(minScaled)}.`,
    };
  }

  if (availableStock !== null && availableStock !== undefined) {
    const stockScaled = toScaledInt(availableStock);
    if (stockScaled <= 0) {
      return { valid: false, message: 'Currently out of stock.' };
    }
    if (qScaled > stockScaled) {
      return {
        valid: false,
        message: `Requested quantity exceeds currently available stock (${fromScaledInt(stockScaled)}).`,
      };
    }
  }

  return { valid: true, message: '' };
}
